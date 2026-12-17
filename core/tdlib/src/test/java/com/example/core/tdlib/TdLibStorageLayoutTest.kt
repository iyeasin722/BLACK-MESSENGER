package com.example.core.tdlib

import com.example.core.tdlib.config.TdLibStorageLayout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File
import kotlin.io.path.createTempDirectory

class TdLibStorageLayoutTest {

    private lateinit var baseDir: File
    private lateinit var layout: TdLibStorageLayout

    @Before
    fun setUp() {
        baseDir = createTempDirectory("tdlib_layout_test").toFile()
        layout = TdLibStorageLayout(baseDir)
    }

    @After
    fun tearDown() {
        baseDir.deleteRecursively()
    }

    @Test
    fun `default and blank account ids preserve legacy isolated directory layout`() {
        val defaultDirs = layout.resolve("default")
        val blankDirs = layout.resolve("   ")

        assertEquals(File(baseDir, "tdlib_isolated/db").canonicalFile, defaultDirs.databaseDir)
        assertEquals(File(baseDir, "tdlib_isolated/files").canonicalFile, defaultDirs.filesDir)
        assertEquals(File(baseDir, "tdlib_isolated/staging").canonicalFile, layout.stagingDir.canonicalFile)
        assertEquals(defaultDirs.databaseDir, blankDirs.databaseDir)
        assertEquals(defaultDirs.filesDir, blankDirs.filesDir)
    }

    @Test
    fun `simple alphanumeric secondary account ids stay directly readable`() {
        val dirs = layout.resolve("user_123-alt")
        assertEquals("user_123-alt", dirs.directoryKey)
        assertEquals(File(baseDir, "tdlib_accounts/user_123-alt/db").canonicalFile, dirs.databaseDir)
        assertEquals(File(baseDir, "tdlib_accounts/user_123-alt/files").canonicalFile, dirs.filesDir)
    }

    @Test
    fun `traversal and reserved account ids stay strictly confined and do not collide`() {
        val basePrefix = baseDir.canonicalFile.path + File.separator
        val malicious = listOf("../escape", "a/../../b", ".", "..", "...", "..\\win", "DEFAULT", "user@example.com")
        val resolvedKeys = mutableSetOf<String>()

        for (id in malicious) {
            val dirs = layout.ensureDirectories(id)
            assertTrue("Expected ${dirs.databaseDir} inside $basePrefix", dirs.databaseDir.canonicalPath.startsWith(basePrefix))
            assertTrue("Expected ${dirs.filesDir} inside $basePrefix", dirs.filesDir.canonicalPath.startsWith(basePrefix))
            assertNotEquals("default", dirs.directoryKey)
            assertTrue("Expected deterministic hashed prefix for '$id'", dirs.directoryKey.startsWith("acct_"))
            resolvedKeys += dirs.directoryKey
        }
        assertEquals(malicious.size, resolvedKeys.size)
        assertNotEquals(layout.resolve("../escape").directoryKey, layout.resolve("escape").directoryKey)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `null byte in account id is rejected`() {
        layout.resolve("acct\u0000evil")
    }

    @Test
    fun `deleteAccountDirectories removes only target account and preserves staging`() {
        val defaultDirs = layout.ensureDirectories("default")
        val acctADirs = layout.ensureDirectories("acct_a")
        val acctBDirs = layout.ensureDirectories("acct_b")

        File(defaultDirs.databaseDir, "td.binlog").writeText("d")
        File(acctADirs.databaseDir, "td.binlog").writeText("a")
        File(acctBDirs.databaseDir, "td.binlog").writeText("b")
        File(layout.stagingDir, "pending.tmp").writeText("s")

        assertTrue(layout.deleteAccountDirectories("acct_a"))
        assertFalse(acctADirs.databaseDir.parentFile!!.exists())
        assertTrue(File(defaultDirs.databaseDir, "td.binlog").exists())
        assertTrue(File(acctBDirs.databaseDir, "td.binlog").exists())
        assertTrue(File(layout.stagingDir, "pending.tmp").exists())

        assertTrue(layout.deleteAccountDirectories("default"))
        assertFalse(defaultDirs.databaseDir.exists())
        assertFalse(defaultDirs.filesDir.exists())
        assertTrue(File(layout.stagingDir, "pending.tmp").exists())

        assertTrue(layout.clearStagingDir())
        assertTrue(layout.stagingDir.exists())
        assertEquals(0, layout.stagingDir.listFiles()?.size ?: 0)
    }
}
