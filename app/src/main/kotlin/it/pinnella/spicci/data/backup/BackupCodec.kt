package it.pinnella.spicci.data.backup

import it.pinnella.spicci.data.db.PaymentMethodNames
import it.pinnella.spicci.domain.calc.UntypedPaymentMethod
import it.pinnella.spicci.domain.calc.upgradePaymentMethods
import it.pinnella.spicci.domain.model.PaymentMethodType
import java.nio.ByteBuffer
import java.nio.charset.CodingErrorAction
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject

// Reads and writes the backup file. Only the JSON tree of kotlinx.serialization is used: every
// field is then checked by hand, so the reading is strict (docs/sessioni/M4.md):
// - unknown or missing keys are refused, at every level;
// - amounts, ids, positions and counts are JSON whole numbers: 12.5, 1e3 or "1250" are refused;
// - dates, months and moments must be written exactly as the app writes them
//   ("2026-11-16", "2026-11", "2026-11-16T09:00:00.123Z"), so 2026-02-30 is refused.
// Consistency between tables is checked afterwards by validateBackup.

sealed interface DecodeResult {
    data class Decoded(val file: BackupFile) : DecodeResult

    /** `schemaVersion` greater than the one this app knows: "file creato da una versione più recente". */
    data object NewerVersion : DecodeResult

    /** Not a Spicci backup, or not one this app could have written. [reason] is for tests and logs. */
    data class Invalid(val reason: String) : DecodeResult
}

private val PrettyJson = Json { prettyPrint = true }

/** The file as UTF-8 bytes, keys in the order of docs/PIANO-TECNICO.md, section 5. */
fun encodeBackup(file: BackupFile): ByteArray =
    escapeLoneSurrogates(PrettyJson.encodeToString(JsonObject.serializer(), toJson(file))).toByteArray(Charsets.UTF_8)

/**
 * A text typed or pasted on the phone may hold half of an emoji (a lone UTF-16 surrogate). UTF-8
 * cannot carry it and would write "?", so the file would not read back identical and could never be
 * exported. Written as a JSON escape (backslash, "u", four hex digits) it is plain ASCII and reads
 * back as the same text. Lone surrogates can only be inside strings: keys and syntax are the app's own.
 */
internal fun escapeLoneSurrogates(json: String): String {
    if (json.none { it.isSurrogate() }) return json
    val out = StringBuilder(json.length + 16)
    var i = 0
    while (i < json.length) {
        val c = json[i]
        when {
            c.isHighSurrogate() && i + 1 < json.length && json[i + 1].isLowSurrogate() -> {
                out.append(c).append(json[i + 1])
                i++
            }
            c.isSurrogate() -> out.append('\\').append('u').append(c.code.toString(16).padStart(4, '0'))
            else -> out.append(c)
        }
        i++
    }
    return out.toString()
}

/** Decodes [bytes]; never throws. */
fun decodeBackup(bytes: ByteArray, names: PaymentMethodNames): DecodeResult {
    val text = try {
        Charsets.UTF_8.newDecoder()
            .onMalformedInput(CodingErrorAction.REPORT)
            .onUnmappableCharacter(CodingErrorAction.REPORT)
            .decode(ByteBuffer.wrap(bytes))
            .toString()
    } catch (e: Exception) {
        return DecodeResult.Invalid("not UTF-8")
    }
    val root = try {
        Json.parseToJsonElement(text)
    } catch (e: Exception) {
        return DecodeResult.Invalid("not JSON: ${e.message}")
    }
    return try {
        // The JSON tree keeps the last of two equal keys without a word: the app never writes one twice.
        if (hasRepeatedKey(text)) return DecodeResult.Invalid("repeated key")
        val file = root.obj("file")
        // Format and version first: a newer file may have other keys, and still deserves its own message.
        if (file.field("format", "file").string("format") != BACKUP_FORMAT) return DecodeResult.Invalid("format")
        val version = file.field("schemaVersion", "file").long("schemaVersion")
        when {
            version > BACKUP_SCHEMA_VERSION -> DecodeResult.NewerVersion
            version == 1L -> DecodeResult.Decoded(readVersion1(file, names))
            version == 2L -> DecodeResult.Decoded(readVersion2(file))
            else -> DecodeResult.Invalid("schemaVersion $version")
        }
    } catch (e: Exception) {
        // BackupFormatException, or java.time / arithmetic errors on absurd values.
        DecodeResult.Invalid(e.message ?: e.javaClass.simpleName)
    }
}

private val RootKeys = setOf(
    "format", "schemaVersion", "exportedAt", "appVersion", "counts", "expensesTotalCents",
    "categories", "subcategories", "paymentMethods", "budgets", "expenses",
)
private val CountKeys = setOf("categories", "subcategories", "paymentMethods", "budgets", "expenses")
private val CategoryKeys = setOf("id", "name", "colorIndex", "iconKey", "position", "archived")
private val SubcategoryKeys = setOf("id", "categoryId", "name", "position", "archived")
private val PaymentMethodKeysV1 = setOf("id", "name", "position", "archived")
private val PaymentMethodKeys = PaymentMethodKeysV1 + "type"
private val BudgetKeys = setOf("validFrom", "amountCents")
private val ExpenseKeys = setOf(
    "id", "amountCents", "date", "categoryId", "subcategoryId", "paymentMethodId", "note", "createdAt",
)

private fun readVersion2(file: JsonObject): BackupFile = readFile(file) { methods ->
    methods.rows("paymentMethods", PaymentMethodKeys) { row, at ->
        BackupPaymentMethod(
            id = row.getValue("id").long("$at.id"),
            name = row.getValue("name").string("$at.name"),
            type = row.getValue("type").string("$at.type").let { PaymentMethodType.fromKey(it) ?: fail("$at.type: $it") },
            position = row.getValue("position").int("$at.position"),
            archived = row.getValue("archived").boolean("$at.archived"),
        )
    }
}

/**
 * Files up to 1.1.1: the methods have no type and get one as in the database migration. The methods added by the
 * upgrade are also added to the count written in the file, so a count that was wrong stays wrong and is refused.
 */
private fun readVersion1(file: JsonObject, names: PaymentMethodNames): BackupFile {
    var added = 0
    val read = readFile(file) { methods ->
        val old = methods.rows("paymentMethods", PaymentMethodKeysV1) { row, at ->
            UntypedPaymentMethod(
                id = row.getValue("id").long("$at.id"),
                name = row.getValue("name").string("$at.name"),
                position = row.getValue("position").int("$at.position"),
                archived = row.getValue("archived").boolean("$at.archived"),
            )
        }
        val upgraded = upgradePaymentMethods(old, names.electronic, names.payPal)
        added = upgraded.size - old.size
        upgraded.sortedBy { it.id }.map { BackupPaymentMethod(it.id, it.name, it.type, it.position, it.archived) }
    }
    return read.copy(counts = read.counts.copy(paymentMethods = Math.addExact(read.counts.paymentMethods, added)))
}

/** What all versions have in common; [readMethods] reads the payment methods, the only part that differs. */
private fun readFile(file: JsonObject, readMethods: (JsonElement) -> List<BackupPaymentMethod>): BackupFile {
    file.requireKeys(RootKeys, "file")
    val counts = file.getValue("counts").obj("counts").let { c ->
        c.requireKeys(CountKeys, "counts")
        BackupCounts(
            categories = c.getValue("categories").int("counts.categories"),
            subcategories = c.getValue("subcategories").int("counts.subcategories"),
            paymentMethods = c.getValue("paymentMethods").int("counts.paymentMethods"),
            budgets = c.getValue("budgets").int("counts.budgets"),
            expenses = c.getValue("expenses").int("counts.expenses"),
        )
    }
    return BackupFile(
        exportedAt = file.getValue("exportedAt").instant("exportedAt"),
        appVersion = file.getValue("appVersion").string("appVersion"),
        counts = counts,
        expensesTotalCents = file.getValue("expensesTotalCents").long("expensesTotalCents"),
        categories = file.getValue("categories").rows("categories", CategoryKeys) { row, at ->
            BackupCategory(
                id = row.getValue("id").long("$at.id"),
                name = row.getValue("name").string("$at.name"),
                colorIndex = row.getValue("colorIndex").int("$at.colorIndex"),
                iconKey = row.getValue("iconKey").string("$at.iconKey"),
                position = row.getValue("position").int("$at.position"),
                archived = row.getValue("archived").boolean("$at.archived"),
            )
        },
        subcategories = file.getValue("subcategories").rows("subcategories", SubcategoryKeys) { row, at ->
            BackupSubcategory(
                id = row.getValue("id").long("$at.id"),
                categoryId = row.getValue("categoryId").long("$at.categoryId"),
                name = row.getValue("name").string("$at.name"),
                position = row.getValue("position").int("$at.position"),
                archived = row.getValue("archived").boolean("$at.archived"),
            )
        },
        paymentMethods = readMethods(file.getValue("paymentMethods")),
        budgets = file.getValue("budgets").rows("budgets", BudgetKeys) { row, at ->
            BackupBudget(
                validFrom = row.getValue("validFrom").month("$at.validFrom"),
                amountCents = row.getValue("amountCents").long("$at.amountCents"),
            )
        },
        expenses = file.getValue("expenses").rows("expenses", ExpenseKeys) { row, at ->
            BackupExpense(
                id = row.getValue("id").long("$at.id"),
                amountCents = row.getValue("amountCents").long("$at.amountCents"),
                date = row.getValue("date").date("$at.date"),
                categoryId = row.getValue("categoryId").long("$at.categoryId"),
                subcategoryId = row.getValue("subcategoryId").longOrNull("$at.subcategoryId"),
                paymentMethodId = row.getValue("paymentMethodId").longOrNull("$at.paymentMethodId"),
                note = row.getValue("note").stringOrNull("$at.note"),
                createdAtMillis = row.getValue("createdAt").instant("$at.createdAt").toEpochMilli(),
            )
        },
    )
}

private fun toJson(file: BackupFile): JsonObject = buildJsonObject {
    put("format", BACKUP_FORMAT)
    put("schemaVersion", BACKUP_SCHEMA_VERSION)
    put("exportedAt", file.exportedAt.toString())
    put("appVersion", file.appVersion)
    putJsonObject("counts") {
        put("categories", file.counts.categories)
        put("subcategories", file.counts.subcategories)
        put("paymentMethods", file.counts.paymentMethods)
        put("budgets", file.counts.budgets)
        put("expenses", file.counts.expenses)
    }
    put("expensesTotalCents", file.expensesTotalCents)
    putJsonArray("categories") {
        file.categories.forEach {
            addJsonObject {
                put("id", it.id)
                put("name", it.name)
                put("colorIndex", it.colorIndex)
                put("iconKey", it.iconKey)
                put("position", it.position)
                put("archived", it.archived)
            }
        }
    }
    putJsonArray("subcategories") {
        file.subcategories.forEach {
            addJsonObject {
                put("id", it.id)
                put("categoryId", it.categoryId)
                put("name", it.name)
                put("position", it.position)
                put("archived", it.archived)
            }
        }
    }
    putJsonArray("paymentMethods") {
        file.paymentMethods.forEach {
            addJsonObject {
                put("id", it.id)
                put("name", it.name)
                put("type", it.type.key)
                put("position", it.position)
                put("archived", it.archived)
            }
        }
    }
    putJsonArray("budgets") {
        file.budgets.forEach {
            addJsonObject {
                put("validFrom", it.validFrom.toString())
                put("amountCents", it.amountCents)
            }
        }
    }
    putJsonArray("expenses") {
        file.expenses.forEach {
            addJsonObject {
                put("id", it.id)
                put("amountCents", it.amountCents)
                put("date", it.date.toString())
                put("categoryId", it.categoryId)
                put("subcategoryId", it.subcategoryId)
                put("paymentMethodId", it.paymentMethodId)
                put("note", it.note)
                put("createdAt", Instant.ofEpochMilli(it.createdAtMillis).toString())
            }
        }
    }
}

/**
 * True when an object of [text] has the same key twice. [text] must already be valid strict JSON
 * (so strings are always in double quotes and nothing else contains a quote).
 */
internal fun hasRepeatedKey(text: String): Boolean {
    // One entry per open object (its keys so far) or array (null).
    val open = ArrayDeque<MutableSet<String>?>()
    var expectingKey = false
    var i = 0
    while (i < text.length) {
        when (text[i]) {
            '{' -> {
                open.addLast(mutableSetOf())
                expectingKey = true
            }
            '[' -> {
                open.addLast(null)
                expectingKey = false
            }
            '}', ']' -> {
                open.removeLast()
                expectingKey = false
            }
            ',' -> expectingKey = open.lastOrNull() != null
            ':' -> expectingKey = false
            '"' -> {
                var end = i + 1
                while (text[end] != '"') end += if (text[end] == '\\') 2 else 1
                if (expectingKey) {
                    // Compare keys as JSON reads them: "format" is "format".
                    val raw = text.substring(i + 1, end)
                    val key = if ('\\' !in raw) raw else (Json.parseToJsonElement("\"$raw\"") as JsonPrimitive).content
                    if (!checkNotNull(open.last()).add(key)) return true
                    expectingKey = false
                }
                i = end
            }
        }
        i++
    }
    return false
}

// --- Strict field readers ---

private class BackupFormatException(message: String) : Exception(message)

private fun fail(message: String): Nothing = throw BackupFormatException(message)

/** A whole number as JSON writes it: optional minus, no leading zeros, no fraction, no exponent. */
private val WholeNumber = Regex("-?(0|[1-9][0-9]*)")

/**
 * Dates, months and moments start with a four-digit year without sign. java.time writes years
 * beyond 9999 or before 0 with a sign, and a negative year would break the yyyymm budget key.
 */
private val FourDigitYear = Regex("[0-9]{4}-.*")

private fun JsonElement.obj(where: String): JsonObject = this as? JsonObject ?: fail("$where: not an object")

private fun JsonObject.field(key: String, where: String): JsonElement = this[key] ?: fail("$where: missing $key")

private fun JsonObject.requireKeys(expected: Set<String>, where: String) {
    if (keys != expected) {
        fail("$where: unknown keys ${keys - expected}, missing keys ${expected - keys}")
    }
}

private fun <T> JsonElement.rows(where: String, keys: Set<String>, read: (JsonObject, String) -> T): List<T> {
    val array = this as? JsonArray ?: fail("$where: not an array")
    return array.mapIndexed { index, element ->
        val at = "$where[$index]"
        val row = element.obj(at)
        row.requireKeys(keys, at)
        read(row, at)
    }
}

private fun JsonElement.long(where: String): Long {
    val primitive = this as? JsonPrimitive
    if (primitive == null || primitive is JsonNull || primitive.isString || !WholeNumber.matches(primitive.content)) {
        fail("$where: not a whole number")
    }
    return primitive.content.toLongOrNull() ?: fail("$where: out of range")
}

private fun JsonElement.int(where: String): Int {
    val value = long(where)
    if (value < Int.MIN_VALUE || value > Int.MAX_VALUE) fail("$where: out of range")
    return value.toInt()
}

private fun JsonElement.longOrNull(where: String): Long? = if (this is JsonNull) null else long(where)

private fun JsonElement.string(where: String): String {
    val primitive = this as? JsonPrimitive
    if (primitive == null || !primitive.isString) fail("$where: not a string")
    return primitive.content
}

private fun JsonElement.stringOrNull(where: String): String? = if (this is JsonNull) null else string(where)

private fun JsonElement.boolean(where: String): Boolean {
    val primitive = this as? JsonPrimitive
    if (primitive == null || primitive.isString) fail("$where: not true or false")
    return when (primitive.content) {
        "true" -> true
        "false" -> false
        else -> fail("$where: not true or false")
    }
}

/** "2026-11-16": a real calendar day, written as LocalDate writes it. */
private fun JsonElement.date(where: String): LocalDate {
    val text = string(where)
    val date = runCatching { LocalDate.parse(text) }.getOrNull()
    if (!FourDigitYear.matches(text) || date == null || date.toString() != text) fail("$where: not a date")
    return date
}

/** "2026-11": a real month, written as YearMonth writes it. */
private fun JsonElement.month(where: String): YearMonth {
    val text = string(where)
    val month = runCatching { YearMonth.parse(text) }.getOrNull()
    if (!FourDigitYear.matches(text) || month == null || month.toString() != text) fail("$where: not a month")
    return month
}

/** "2026-11-16T09:00:00.123Z": a UTC moment to the millisecond, written as Instant writes it. */
private fun JsonElement.instant(where: String): Instant {
    val text = string(where)
    val instant = runCatching { Instant.parse(text) }.getOrNull()
    if (!FourDigitYear.matches(text) || instant == null || instant.toString() != text || instant.nano % 1_000_000 != 0) fail("$where: not a moment")
    return instant
}
