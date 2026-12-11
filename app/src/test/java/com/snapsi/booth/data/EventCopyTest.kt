package com.snapsi.booth.data

import androidx.room.Room
import com.snapsi.booth.core.event.EventConfig
import com.snapsi.booth.core.event.GuestFlowConfig
import com.snapsi.booth.core.event.IdleConfig
import com.snapsi.booth.core.event.IdleMode
import com.snapsi.booth.core.event.LayoutSelection
import com.snapsi.booth.core.event.PricePackage
import com.snapsi.booth.core.event.SetupState
import com.snapsi.booth.core.event.StripTexts
import com.snapsi.booth.data.db.AppDatabase
import com.snapsi.booth.data.db.AssetEntity
import com.snapsi.booth.data.db.EventAssetEntity
import com.snapsi.booth.data.db.EventEntity
import com.snapsi.booth.data.db.PaymentRecordEntity
import com.snapsi.booth.data.db.SessionEntity
import com.snapsi.booth.data.db.ShareRecordEntity
import com.snapsi.booth.data.db.VoucherEntity
import com.snapsi.booth.data.files.AppFiles
import com.snapsi.booth.data.repo.EventCopy
import com.snapsi.booth.design.DesignCheckApp
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.File

/** 1.1.0 "Salin dari acara sebelumnya": the setup is copied (config, asset links, staff files); records and photos never. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = DesignCheckApp::class)
class EventCopyTest {
    private lateinit var db: AppDatabase
    private lateinit var files: AppFiles

    @Before fun setUp() {
        val ctx = RuntimeEnvironment.getApplication()
        db = Room.inMemoryDatabaseBuilder(ctx, AppDatabase::class.java).allowMainThreadQueries().build()
        files = AppFiles(ctx)
    }

    @After fun tearDown() = db.close()

    private fun event(id: String, cfg: EventConfig) = EventEntity(id, id, 1, 1, "Snapsi test", "dev", EventConfig.CURRENT_VERSION, EventConfig.encode(cfg))

    @Test fun copiesSetupButNoRecords() = runBlocking {
        val source = EventConfig(
            layouts = LayoutSelection(listOf("lay-1")),
            texts = StripTexts(coupleNames = "Ayu & Bima"),
            flow = GuestFlowConfig(packages = listOf(PricePackage("p1", "1 strip", 20_000, 1))),
            idle = IdleConfig(mode = IdleMode.IMAGE, imageFile = "idleimage_1.jpg"),
            date = "2026-12-12",
            setup = SetupState(tracked = true, confirmed = listOf("name", "layouts", "packages")),
        )
        db.events().upsert(event("src", source))
        db.events().upsert(event("dst", EventConfig.newEventDefaults().copy(date = "2027-01-05")))
        // Records, sessions and vouchers of the source event.
        db.sessions().upsert(SessionEntity("s1", "src", "lay-1", "photo", "done", 3, "[]", "pay1", 1, 1))
        db.shares().insert(ShareRecordEntity("sh1", "src", "s1", "[1]", "print", null, 1, "sent", 1, null, null, "pay1", 1, 1))
        db.payments().insert(PaymentRecordEntity("pay1", "src", "s1", "dev", "staticQris", 20_000, "session", 1, "paid", "staff", null, null, null, false, 1, 1, null, null))
        db.vouchers().insertAll(listOf(VoucherEntity("ABCD1234", "src", 1, 1, 0, null, 1)))
        // A backdrop asset link and a staff file (idle image).
        db.assets().insert(AssetEntity("a1", "f".repeat(64), "png", "image/png", 10, 1, 1, "bg.png", "background", 1))
        db.assets().link(EventAssetEntity("src", "a1", "backdrop", 0))
        File(files.eventFiles("src"), "idleimage_1.jpg").writeBytes(byteArrayOf(1, 2, 3))

        assertTrue(EventCopy(db, files).copySetup("src", "dst"))

        val copied = EventConfig.decode(db.events().get("dst")!!.configJson).first
        assertEquals(source.layouts, copied.layouts)
        assertEquals(source.texts, copied.texts)
        assertEquals(source.flow, copied.flow)
        assertEquals(source.idle, copied.idle)
        assertEquals("2027-01-05", copied.date)
        assertEquals(SetupState(tracked = true), copied.setup)
        assertEquals("dst", db.events().get("dst")!!.name)
        assertEquals(listOf("a1"), db.assets().forEvent("dst").map { it.assetId })
        assertTrue(File(files.eventFiles("dst"), "idleimage_1.jpg").isFile)
        // Nothing of the guests' data comes along.
        assertTrue(db.sessions().forEvent("dst").isEmpty())
        assertTrue(db.shares().forEvent("dst").isEmpty())
        assertTrue(db.payments().forEvent("dst").isEmpty())
        assertTrue(db.vouchers().forEvent("dst").isEmpty())
        // The source keeps everything.
        assertEquals(1, db.shares().forEvent("src").size)
        assertEquals(1, db.payments().forEvent("src").size)
        assertFalse(EventCopy(db, files).copySetup("src", "src"))
        assertFalse(EventCopy(db, files).copySetup("missing", "dst"))
    }
}
