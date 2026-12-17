package it.pinnella.spicci.data.db

import androidx.room3.migration.Migration
import androidx.sqlite.SQLiteConnection
import it.pinnella.spicci.domain.calc.UntypedPaymentMethod
import it.pinnella.spicci.domain.calc.upgradePaymentMethods

/**
 * Version 2 (1.2.0, F25): payment methods get a type. Only `payment_method` changes: no expense is read or
 * written, and every method keeps its id. Room runs the whole migration in one transaction, so a failure
 * leaves the version 1 file as it was. The rule is [upgradePaymentMethods], shared with the import of old backups.
 */
class Migration1To2(private val names: PaymentMethodNames) : Migration(1, 2) {
    override suspend fun migrate(connection: SQLiteConnection) {
        connection.prepare("ALTER TABLE payment_method ADD COLUMN type TEXT NOT NULL DEFAULT 'electronic'").use { it.step() }

        val old = buildList {
            connection.prepare("SELECT id, name, position, archived FROM payment_method ORDER BY position, id").use {
                while (it.step()) {
                    add(UntypedPaymentMethod(it.getLong(0), it.getText(1), it.getLong(2).toInt(), it.getLong(3) != 0L))
                }
            }
        }
        val oldIds = old.map { it.id }.toSet()
        val (kept, added) = upgradePaymentMethods(old, names.electronic, names.payPal).partition { it.id in oldIds }

        connection.prepare("UPDATE payment_method SET name = ?, type = ?, position = ? WHERE id = ?").use {
            for (method in kept) {
                it.bindText(1, method.name)
                it.bindText(2, method.type.key)
                it.bindLong(3, method.position.toLong())
                it.bindLong(4, method.id)
                it.step()
                it.reset()
            }
        }
        connection.prepare("INSERT INTO payment_method (id, name, type, position, archived) VALUES (?, ?, ?, ?, 0)").use {
            for (method in added) {
                it.bindLong(1, method.id)
                it.bindText(2, method.name)
                it.bindText(3, method.type.key)
                it.bindLong(4, method.position.toLong())
                it.step()
                it.reset()
            }
        }
    }
}
