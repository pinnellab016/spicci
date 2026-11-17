package it.pinnella.spicci.data.db

import android.content.Context
import androidx.room3.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class PaymentMethodDaoTest {
    private lateinit var db: AppDatabase
    private lateinit var dao: PaymentMethodDao

    @Before
    fun createDb() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder<AppDatabase>(context)
            .setDriver(BundledSQLiteDriver())
            .build()
        dao = db.paymentMethodDao()
    }

    @After
    fun closeDb() {
        db.close()
    }

    @Test
    fun insertedMethodsComeBackOrderedByPosition() = runTest {
        dao.insert(PaymentMethodEntity(name = "Carta", position = 1))
        dao.insert(PaymentMethodEntity(name = "Contanti", position = 0))
        dao.insert(PaymentMethodEntity(name = "Bonifico", position = 2, archived = true))

        val all = dao.getAll()

        assertEquals(listOf("Contanti", "Carta", "Bonifico"), all.map { it.name })
        assertEquals(listOf(false, false, true), all.map { it.archived })
        assertEquals(3, all.map { it.id }.toSet().size)
    }
}
