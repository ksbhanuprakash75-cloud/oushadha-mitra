import android.app.PendingIntent
import android.content.*
import android.net.Uri
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.oushadhamitra.app.alarm.*
import com.oushadhamitra.app.data.*
import com.oushadhamitra.app.domain.*
import com.oushadhamitra.app.pdf.*
import java.io.File
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DeviceTest {
    private val runner = InstrumentationRegistry.getInstrumentation()
    private val c = runner.targetContext

    @Test
    fun documentPersistence() = runBlocking {
        val f = File(c.cacheDir, uid())
        runner.context.assets.open("practice.pdf").use { input ->
            f.outputStream().use { input.copyTo(it) }
        }
        val doc = c.readPdf(Uri.fromFile(f))
        assertEquals("Practice Card", parse(doc.original).fields["Medicine"])
        assertEquals(2, page(doc.path, 0).count)
        val dbName = uid()
        val mark = matches(doc, "m", "paper token").last()
        assertEquals(1, mark.page)
        val first = Room.databaseBuilder(c, Db::class.java, dbName).build()
        first.store().apply {
            put(Patient("p", "Demo"))
            put(doc)
            put(Medicine("m", "p", "Card", "token", "", "", doc.id, "", true))
            put(mark)
        }
        first.close()
        val second = Room.databaseBuilder(c, Db::class.java, dbName).build()
        assertEquals(mark, second.store().watchPdfHighlight().first().single())
        second.close()
        c.deleteDatabase(dbName)
        File(doc.path).delete()
        f.delete()
        Unit
    }

    @Test
    fun offlineAndAlarm() {
        assertEquals(
            android.content.pm.PackageManager.PERMISSION_DENIED,
            c.checkSelfPermission(android.Manifest.permission.INTERNET),
        )
        register(c, System.currentTimeMillis() + 600000)
        assertNotNull(
            PendingIntent.getBroadcast(
                c,
                1,
                Intent(c, Wake::class.java),
                PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
            )
        )
        register(c, Long.MAX_VALUE)
    }

    @Test
    fun duplicateActionAndCorrection() = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(c, Db::class.java).build()
        try {
            val repo = Repository(db, c)
            val dao = db.store()
            val now = System.currentTimeMillis()
            dao.put(Patient("p", "Practice"))
            dao.put(Medicine("m", "p", "Token", "Card", "", "", "", "", true))
            dao.put(Schedule("s", "m", "Once", "2030-01-01", "2030-01-01",
                "09:00", "", false, "UTC", now, false))
            dao.put(ReminderOccurrence("o", "s", now, now, "TRIGGERED", "Demo", 0))
            repo.adjust("m", 8)
            repo.action("o", "TAKEN")
            repo.action("o", "TAKEN")
            assertEquals(7, dao.getMedicineStock("m")!!.count)
            assertEquals(1, dao.watchMedicationLog().first().size)
            repo.action("o", "SKIPPED", correction = true)
            assertEquals(8, dao.getMedicineStock("m")!!.count)
            assertEquals(2, dao.watchAuditLog().first().size)
        } finally {
            db.close()
        }
    }

    @Test
    fun activityRecreation() {
        androidx.test.core.app.ActivityScenario.launch(
            com.oushadhamitra.app.MainActivity::class.java
        ).use { scenario ->
            scenario.recreate()
            scenario.onActivity {
                assertTrue(it.window.attributes.flags and
                    android.view.WindowManager.LayoutParams.FLAG_SECURE != 0)
            }
        }
    }
}
