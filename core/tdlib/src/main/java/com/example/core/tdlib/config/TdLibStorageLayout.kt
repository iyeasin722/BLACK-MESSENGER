package com.example.core.tdlib.config

import java.io.File
import java.security.MessageDigest

/**
 * Isolated on-disk directories assigned to a single Telegram Mode account.
 */
data class TdLibAccountDirectories(
    val accountId: String,
    val directoryKey: String,
    val databaseDir: File,
    val filesDir: File
)

/**
 * Resolves and manages isolated TDLib storage directories under the app's private files root
 * with strict canonical-path confinement.
 *
 * Preserves the existing directory layout so active sessions on disk remain compatible:
 * - Default account (`"default"`): `tdlib_isolated/db`, `tdlib_isolated/files`, `tdlib_isolated/staging`
 * - Secondary accounts: `tdlib_accounts/<safe_key>/db`, `tdlib_accounts/<safe_key>/files`
 */
class TdLibStorageLayout(rootBaseDir: File) {

    private val canonicalBase: File = rootBaseDir.canonicalFile
    private val defaultRoot: File = File(canonicalBase, DEFAULT_ROOT_DIR)
    private val multiAccountRoot: File = File(canonicalBase, ACCOUNTS_ROOT_DIR)

    val defaultDatabaseDir: File = File(defaultRoot, DB_SUBDIR)
    val defaultFilesDir: File = File(defaultRoot, FILES_SUBDIR)
    val stagingDir: File = File(defaultRoot, STAGING_SUBDIR)

    fun resolve(accountId: String): TdLibAccountDirectories {
        val trimmed = accountId.trim()
        if (trimmed.isEmpty() || trimmed == DEFAULT_ACCOUNT_ID) {
            return TdLibAccountDirectories(
                accountId = DEFAULT_ACCOUNT_ID,
                directoryKey = DEFAULT_ACCOUNT_ID,
                databaseDir = requireConfined(defaultDatabaseDir),
                filesDir = requireConfined(defaultFilesDir)
            )
        }
        val key = sanitizeAccountDirectoryKey(trimmed)
        val accountRoot = requireConfined(File(multiAccountRoot, key))
        return TdLibAccountDirectories(
            accountId = trimmed,
            directoryKey = key,
            databaseDir = requireConfined(File(accountRoot, DB_SUBDIR)),
            filesDir = requireConfined(File(accountRoot, FILES_SUBDIR))
        )
    }

    fun databaseDirFor(accountId: String): File = resolve(accountId).databaseDir

    fun filesDirFor(accountId: String): File = resolve(accountId).filesDir

    fun ensureDirectories(accountId: String): TdLibAccountDirectories {
        val dirs = resolve(accountId)
        ensureDir(dirs.databaseDir)
        ensureDir(dirs.filesDir)
        ensureDir(requireConfined(stagingDir))
        return dirs
    }

    fun deleteAccountDirectories(accountId: String): Boolean {
        val trimmed = accountId.trim()
        return if (trimmed.isEmpty() || trimmed == DEFAULT_ACCOUNT_ID) {
            val dbDeleted = deleteIfExists(requireConfined(defaultDatabaseDir))
            val filesDeleted = deleteIfExists(requireConfined(defaultFilesDir))
            dbDeleted && filesDeleted
        } else {
            val key = sanitizeAccountDirectoryKey(trimmed)
            val accountRoot = requireConfined(File(multiAccountRoot, key))
            deleteIfExists(accountRoot)
        }
    }

    fun clearStagingDir(): Boolean {
        val staging = requireConfined(stagingDir)
        if (!staging.exists()) return true
        val deleted = staging.deleteRecursively()
        return deleted && staging.mkdirs()
    }

    private fun ensureDir(dir: File) {
        val confined = requireConfined(dir)
        if (!confined.exists()) {
            confined.mkdirs()
        }
    }

    private fun deleteIfExists(target: File): Boolean {
        val canonical = target.canonicalFile
        check(canonical != canonicalBase && canonical != multiAccountRoot.canonicalFile && canonical != defaultRoot.canonicalFile) {
            "Refusing to delete protected TDLib root directory."
        }
        return if (canonical.exists()) canonical.deleteRecursively() else true
    }

    private fun requireConfined(candidate: File): File {
        val canonical = candidate.canonicalFile
        val basePath = canonicalBase.path.let { if (it.endsWith(File.separator)) it else it + File.separator }
        check(canonical.path.startsWith(basePath)) {
            "Resolved TDLib path escapes the application storage root."
        }
        return canonical
    }

    companion object {
        const val DEFAULT_ACCOUNT_ID = "default"
        const val DEFAULT_ROOT_DIR = "tdlib_isolated"
        const val ACCOUNTS_ROOT_DIR = "tdlib_accounts"
        const val DB_SUBDIR = "db"
        const val FILES_SUBDIR = "files"
        const val STAGING_SUBDIR = "staging"

        private val SAFE_DIRECT_KEY = Regex("^[a-zA-Z0-9][a-zA-Z0-9_-]{0,63}$")

        /**
         * Preserves simple alphanumeric/`_`/`-` keys directly for backward compatibility with
         * existing sessions, while mapping traversal attempts, reserved names, or special
         * characters to a deterministic, collision-resistant `acct_<hex>` identifier.
         */
        fun sanitizeAccountDirectoryKey(accountId: String): String {
            val trimmed = accountId.trim()
            if (trimmed.isEmpty() || trimmed == DEFAULT_ACCOUNT_ID) return DEFAULT_ACCOUNT_ID
            if (trimmed.contains('\u0000')) {
                throw IllegalArgumentException("Account identifier contains a null character.")
            }
            if (SAFE_DIRECT_KEY.matches(trimmed) && !trimmed.equals(DEFAULT_ACCOUNT_ID, ignoreCase = true)) {
                return trimmed
            }
            return "acct_${sha256Prefix(trimmed)}"
        }

        private fun sha256Prefix(value: String): String {
            val digest = MessageDigest.getInstance("SHA-256").digest(value.toByteArray(Charsets.UTF_8))
            return digest.take(12).joinToString("") { "%02x".format(it) }
        }
    }
}
