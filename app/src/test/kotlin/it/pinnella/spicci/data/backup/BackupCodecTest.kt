package it.pinnella.spicci.data.backup

import it.pinnella.spicci.data.TestMethodNames
import it.pinnella.spicci.domain.model.PaymentMethodType
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupCodecTest {

    private val sample = sampleBackup()
    private val sampleJson: JsonObject = Json.parseToJsonElement(encodeBackup(sample).decodeToString()).jsonObject

    private fun decode(json: JsonObject) = decodeBackup(json.toString().toByteArray(), TestMethodNames)
    private fun decode(text: String) = decodeBackup(text.toByteArray(), TestMethodNames)

    private fun assertInvalid(result: DecodeResult) {
        assertTrue("Expected Invalid, got $result", result is DecodeResult.Invalid)
    }

    // --- Helpers that change one field of the encoded file ---

    private fun JsonObject.with(key: String, value: JsonElement?): JsonObject =
        JsonObject(toMutableMap().apply { if (value == null) remove(key) else put(key, value) })

    private fun JsonObject.withRow(table: String, index: Int = 0, change: (JsonObject) -> JsonObject): JsonObject {
        val rows = (getValue(table) as JsonArray).toMutableList()
        rows[index] = change(rows[index].jsonObject)
        return with(table, JsonArray(rows))
    }

    // --- Round trip ---

    @Test
    fun roundTripGivesTheSameFile() {
        assertEquals(DecodeResult.Decoded(sample), decodeBackup(encodeBackup(sample), TestMethodNames))
    }

    @Test
    fun emptyFileRoundTrips() {
        assertEquals(DecodeResult.Decoded(emptyBackup()), decodeBackup(encodeBackup(emptyBackup()), TestMethodNames))
    }

    @Test
    fun fileLooksLikeThePlan() {
        val text = encodeBackup(sample).decodeToString()
        assertTrue(text.contains("\"format\": \"spicci-backup\""))
        assertTrue(text.contains("\"schemaVersion\": 2"))
        assertTrue(text.contains("\"exportedAt\": \"2026-11-29T10:15:30.789Z\""))
        assertTrue(text.contains("\"validFrom\": \"2026-11\""))
        assertTrue(text.contains("\"date\": \"2026-11-16\""))
        // Milliseconds are kept, and a moment without them is written without fraction.
        assertTrue(text.contains("\"createdAt\": \"2026-11-16T09:00:00.123Z\""))
        assertTrue(text.contains("\"createdAt\": \"2026-11-01T08:00:00Z\""))
        assertTrue(text.contains("\"subcategoryId\": null"))
        assertTrue(text.contains("\"amountCents\": 1250,"))
        // Keys in the order of the plan.
        val keys = sampleJson.keys.toList()
        assertEquals(
            listOf(
                "format", "schemaVersion", "exportedAt", "appVersion", "counts", "expensesTotalCents",
                "categories", "subcategories", "paymentMethods", "budgets", "expenses",
            ),
            keys,
        )
    }

    @Test
    fun millisecondsOfCreatedAtSurvive() {
        val decoded = (decodeBackup(encodeBackup(sample), TestMethodNames) as DecodeResult.Decoded).file
        assertEquals(sample.expenses.map { it.createdAtMillis }, decoded.expenses.map { it.createdAtMillis })
        assertEquals(123L, decoded.expenses[0].createdAtMillis % 1000)
        assertEquals(sample.exportedAt, decoded.exportedAt)
    }

    @Test
    fun accentsAndSymbolsInTextsSurvive() {
        val file = sample.copy(
            categories = sample.categories.map { if (it.id == 1L) it.copy(name = "Caffè & più \"buono\" \\ €") else it },
        ).withCountsAndTotal()
        assertEquals(DecodeResult.Decoded(file), decodeBackup(encodeBackup(file), TestMethodNames))
    }

    /** Half an emoji pasted into a note: UTF-8 cannot carry it, the JSON escape can. */
    @Test
    fun loneSurrogatesInTextsSurvive() {
        val high = "Pizza \uD83D fine"
        val low = "\uDE00 inizio"
        val file = sample.copy(
            expenses = sample.expenses.mapIndexed { i, e -> if (i == 0) e.copy(note = high) else if (i == 1) e.copy(note = low) else e },
        ).withCountsAndTotal()
        val bytes = encodeBackup(file)
        assertEquals(DecodeResult.Decoded(file), decodeBackup(bytes, TestMethodNames))
        val text = bytes.decodeToString()
        assertTrue(text.contains("Pizza \\ud83d fine"))
        assertTrue(text.contains("\\ude00 inizio"))
    }

    @Test
    fun wholeEmojiAreWrittenAsTheyAre() {
        assertEquals("\"a 😀 b\"", escapeLoneSurrogates("\"a 😀 b\""))
        // Half an emoji followed by a whole one: only the half is escaped.
        assertEquals("\"\\ud83d\uD83D\uDE00\"", escapeLoneSurrogates("\"\uD83D\uD83D\uDE00\""))
    }

    // --- Not a backup at all ---

    @Test
    fun truncatedFileIsRefused() {
        val bytes = encodeBackup(sample)
        for (length in listOf(0, 1, bytes.size / 2, bytes.size - 2)) {
            assertInvalid(decodeBackup(bytes.copyOf(length), TestMethodNames))
        }
    }

    @Test
    fun notJsonIsRefused() {
        assertInvalid(decode("questo non è json"))
        assertInvalid(decode("[1, 2, 3]"))
        assertInvalid(decode("\"spicci-backup\""))
        assertInvalid(decode("{}"))
        assertInvalid(decode(sampleJson.toString() + " {}"))
    }

    /** The app never writes a key twice: a file that does is not one of its backups. */
    @Test
    fun repeatedKeyIsRefused() {
        val text = encodeBackup(sample).decodeToString()
        assertInvalid(decode(text.replaceFirst("\"format\": \"spicci-backup\",", "\"format\": \"spicci-backup\", \"format\": \"spicci-backup\",")))
        assertInvalid(decode(text.replaceFirst("\"amountCents\": 1250,", "\"amountCents\": 1250, \"amountCents\": 1,")))
        assertInvalid(decode(text.replaceFirst("\"format\": \"spicci-backup\",", "\"format\": \"spicci-backup\", \"\\u0066ormat\": \"x\",")))
    }

    @Test
    fun repeatedKeyCheckerReadsStringsCorrectly() {
        assertEquals(false, hasRepeatedKey("""{"a": "x\"a\": 1", "b": [{"a": 1}, {"a": 2}], "c": {"a": {"a": 1}}}"""))
        assertEquals(true, hasRepeatedKey("""{"a": [1, 2], "b": {"x": "{\"x\":1}", "x": 2}}"""))
        assertEquals(false, hasRepeatedKey("""["a", "a", {"a": "\\"}]"""))
        assertEquals(false, hasRepeatedKey(encodeBackup(sample).decodeToString()))
    }

    @Test
    fun notUtf8IsRefused() {
        val bytes = encodeBackup(sample).toMutableList()
        bytes.add(10, 0xC3.toByte()) // a lone UTF-8 lead byte
        assertInvalid(decodeBackup(bytes.toByteArray(), TestMethodNames))
    }

    // --- Format and version ---

    @Test
    fun wrongFormatIsRefused() {
        assertInvalid(decode(sampleJson.with("format", JsonPrimitive("altro-backup"))))
        assertInvalid(decode(sampleJson.with("format", null)))
    }

    @Test
    fun newerSchemaVersionIsReportedAsSuch() {
        assertEquals(DecodeResult.NewerVersion, decode(sampleJson.with("schemaVersion", JsonPrimitive(3))))
        // A newer file may have other keys: still "newer version", not "invalid".
        val newer = sampleJson.with("schemaVersion", JsonPrimitive(7)).with("expenses", null).with("conti", JsonArray(emptyList()))
        assertEquals(DecodeResult.NewerVersion, decode(newer))
    }

    @Test
    fun olderOrMissingSchemaVersionIsRefused() {
        assertInvalid(decode(sampleJson.with("schemaVersion", JsonPrimitive(0))))
        assertInvalid(decode(sampleJson.with("schemaVersion", null)))
        assertInvalid(decode(sampleJson.with("schemaVersion", JsonPrimitive("1"))))
    }

    // --- Unknown and missing keys ---

    @Test
    fun unknownKeyIsRefusedAtEveryLevel() {
        assertInvalid(decode(sampleJson.with("extra", JsonPrimitive(1))))
        assertInvalid(decode(sampleJson.with("counts", sampleJson.getValue("counts").jsonObject.with("extra", JsonPrimitive(0)))))
        for (table in listOf("categories", "subcategories", "paymentMethods", "budgets", "expenses")) {
            assertInvalid(decode(sampleJson.withRow(table) { it.with("extra", JsonPrimitive(true)) }))
        }
    }

    @Test
    fun missingKeyIsRefusedAtEveryLevel() {
        for (key in sampleJson.keys - setOf("format", "schemaVersion")) {
            assertInvalid(decode(sampleJson.with(key, null)))
        }
        assertInvalid(decode(sampleJson.with("counts", sampleJson.getValue("counts").jsonObject.with("budgets", null))))
        // A nullable field must still be there, as null.
        for (key in listOf("subcategoryId", "paymentMethodId", "note", "createdAt", "date")) {
            assertInvalid(decode(sampleJson.withRow("expenses") { it.with(key, null) }))
        }
        assertInvalid(decode(sampleJson.withRow("categories") { it.with("iconKey", null) }))
        assertInvalid(decode(sampleJson.withRow("subcategories") { it.with("categoryId", null) }))
    }

    // --- Numbers ---

    @Test
    fun amountsMustBeWholeJsonNumbers() {
        val bad = listOf(JsonPrimitive(12.5), JsonPrimitive(1250.0), JsonPrimitive("1250"), JsonNull, JsonPrimitive(true))
        for (value in bad) {
            assertInvalid(decode(sampleJson.withRow("expenses") { it.with("amountCents", value) }))
            assertInvalid(decode(sampleJson.withRow("budgets") { it.with("amountCents", value) }))
        }
        assertInvalid(decode(sampleJson.with("expensesTotalCents", JsonPrimitive(100081300.0))))
    }

    @Test
    fun exponentAndHugeNumbersAreRefused() {
        val text = encodeBackup(sample).decodeToString()
        assertInvalid(decode(text.replaceFirst("\"amountCents\": 1250,", "\"amountCents\": 1.25e3,")))
        assertInvalid(decode(text.replaceFirst("\"amountCents\": 1250,", "\"amountCents\": 1250e0,")))
        assertInvalid(decode(text.replaceFirst("\"amountCents\": 1250,", "\"amountCents\": 99999999999999999999,")))
        // A position that does not fit an Int.
        assertInvalid(decode(sampleJson.withRow("categories") { it.with("position", JsonPrimitive(3_000_000_000L)) }))
    }

    @Test
    fun idsAndBooleansHaveTheirTypes() {
        assertInvalid(decode(sampleJson.withRow("categories") { it.with("id", JsonPrimitive("1")) }))
        assertInvalid(decode(sampleJson.withRow("categories") { it.with("archived", JsonPrimitive("false")) }))
        assertInvalid(decode(sampleJson.withRow("categories") { it.with("archived", JsonPrimitive(0)) }))
        assertInvalid(decode(sampleJson.withRow("categories") { it.with("name", JsonPrimitive(5)) }))
        assertInvalid(decode(sampleJson.withRow("categories") { it.with("name", JsonNull) }))
        assertInvalid(decode(sampleJson.withRow("expenses") { it.with("note", JsonPrimitive(3)) }))
        assertInvalid(decode(sampleJson.with("categories", JsonObject(emptyMap()))))
    }

    // --- Dates, months, moments ---

    @Test
    fun nonExistentDatesAreRefused() {
        for (date in listOf("2026-02-30", "2026-13-01", "2026-11-31", "2026-1-5", "16/11/2026", "2026-11-16T00:00:00Z", "+2026-11-16", "")) {
            assertInvalid(decode(sampleJson.withRow("expenses") { it.with("date", JsonPrimitive(date)) }))
        }
        // 29 February exists in leap years only.
        assertTrue(decode(sampleJson.withRow("expenses") { it.with("date", JsonPrimitive("2028-02-29")) }) is DecodeResult.Decoded)
        assertInvalid(decode(sampleJson.withRow("expenses") { it.with("date", JsonPrimitive("2027-02-29")) }))
    }

    @Test
    fun nonExistentMonthsAreRefused() {
        for (month in listOf("2026-13", "2026-00", "2026-1", "202611", "2026-11-01", "-0001-01", "+10000-01")) {
            assertInvalid(decode(sampleJson.withRow("budgets") { it.with("validFrom", JsonPrimitive(month)) }))
        }
    }

    @Test
    fun momentsMustBeUtcToTheMillisecond() {
        val bad = listOf(
            "2026-11-16T09:00:00.123456Z", // below the millisecond
            "2026-11-16T10:00:00+01:00", // not UTC
            "2026-11-16T09:00:00.12Z", // not as Instant writes it (".120Z")
            "2026-11-16T09:00:00.000Z", // not as Instant writes it (no fraction)
            "2026-11-16 09:00:00Z",
            "2026-11-16",
            "1763283600000",
        )
        for (moment in bad) {
            assertInvalid(decode(sampleJson.withRow("expenses") { it.with("createdAt", JsonPrimitive(moment)) }))
            assertInvalid(decode(sampleJson.with("exportedAt", JsonPrimitive(moment))))
        }
        assertInvalid(decode(sampleJson.withRow("expenses") { it.with("createdAt", JsonPrimitive(1763283600000L)) }))
    }

    // --- Files of 1.1.1 and before (schema version 1) ---

    @Test
    fun aVersion1FileGetsTheTypesAndTheTwoNewMethods() {
        val decoded = (decode(version1Json()) as DecodeResult.Decoded).file
        assertEquals(
            listOf(
                BackupPaymentMethod(1, "Contanti", PaymentMethodType.Cash, 0, false),
                BackupPaymentMethod(2, "Carta", PaymentMethodType.Electronic, 2, false),
                BackupPaymentMethod(3, "Pagamento elettronico", PaymentMethodType.ElectronicGeneric, 1, false),
                BackupPaymentMethod(4, "Satispay", PaymentMethodType.Electronic, 2, true),
                BackupPaymentMethod(5, "PayPal", PaymentMethodType.Electronic, 3, false),
            ),
            decoded.paymentMethods,
        )
        assertEquals(sample.copy(paymentMethods = decoded.paymentMethods).withCountsAndTotal(), decoded)
        assertEquals(emptyList<BackupIssue>(), validateBackup(decoded))
    }

    @Test
    fun aVersion1FileWithAWrongMethodCountStaysWrong() {
        val json = version1Json()
        val wrong = json.with("counts", json.getValue("counts").jsonObject.with("paymentMethods", JsonPrimitive(4)))
        val decoded = (decode(wrong) as DecodeResult.Decoded).file
        assertTrue(validateBackup(decoded).any { it.error == BackupError.CountMismatch })
    }

    @Test
    fun eachVersionAcceptsOnlyItsOwnMethodKeys() {
        assertInvalid(decode(version1Json().with("schemaVersion", JsonPrimitive(2))))
        assertInvalid(decode(sampleJson.with("schemaVersion", JsonPrimitive(1))))
        assertInvalid(decode(sampleJson.withRow("paymentMethods") { it.with("type", null) }))
    }

    @Test
    fun anUnknownMethodTypeIsRefused() {
        for (type in listOf(JsonPrimitive("crypto"), JsonPrimitive("Cash"), JsonPrimitive(""), JsonPrimitive(1), JsonNull)) {
            assertInvalid(decode(sampleJson.withRow("paymentMethods") { it.with("type", type) }))
        }
    }
}
