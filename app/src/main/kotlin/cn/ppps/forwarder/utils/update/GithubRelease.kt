package cn.ppps.forwarder.utils.update

import com.google.gson.Gson
import com.google.gson.JsonObject

data class ReleaseInfo(
    val tag: String,
    val body: String,
    val downloadUrl: String,
    val sizeBytes: Long,
)

//Parses the GitHub Releases API (/releases/latest) and compares versions; pure functions, easy to unit test
object GithubRelease {

    const val LATEST_URL = "https://api.github.com/repos/M-Vakilzadeh/SmsForwarder/releases/latest"
    const val RELEASES_PAGE = "https://github.com/M-Vakilzadeh/SmsForwarder/releases"

    /**
     * Returns null for drafts, pre-releases, releases without an APK, or unparsable JSON.
     * APKs whose versionCode is not greater than the installed one are skipped: Android rejects them as
     * INSTALL_FAILED_VERSION_DOWNGRADE. The first versionCode digit is the ABI (see abiCodes in build.gradle);
     * universal builds are 9xxxxx and therefore outrank every per-ABI build (2xxxxx-5xxxxx) and every old universal.
     * Among the remaining APKs, prefers the installed ABI, then universal (all ABIs), then the first.
     */
    fun parseLatest(json: String, installedVersionCode: Int = 0): ReleaseInfo? {
        return try {
            val obj = Gson().fromJson(json, JsonObject::class.java) ?: return null
            val tag = obj.get("tag_name")?.takeIf { it.isJsonPrimitive }?.asString ?: return null
            if (obj.get("draft")?.asBoolean == true || obj.get("prerelease")?.asBoolean == true) return null

            val apks = obj.getAsJsonArray("assets")?.mapNotNull { it.asJsonObject }
                ?.filter { it.get("name")?.asString?.endsWith(".apk", ignoreCase = true) == true }
                .orEmpty()
            val candidates = apks.filter {
                installedVersionCode <= 0 ||
                    (versionCodeOf(it.get("name").asString) ?: 0) > installedVersionCode
            }
            val installedAbi = installedVersionCode / 100_000
            val asset = candidates.firstOrNull { installedAbi > 0 && abiPrefix(it.get("name").asString) == installedAbi }
                ?: candidates.firstOrNull { it.get("name").asString.contains("universal", ignoreCase = true) }
                ?: candidates.firstOrNull() ?: return null

            ReleaseInfo(
                tag = tag,
                body = obj.get("body")?.takeIf { it.isJsonPrimitive }?.asString.orEmpty(),
                downloadUrl = asset.get("browser_download_url").asString,
                sizeBytes = asset.get("size")?.asLong ?: 0L,
            )
        } catch (e: Exception) {
            null
        }
    }

    //File names look like SmsF_3.5.0.260921_300055_arm64-v8a_release.apk; returns the versionCode token
    fun versionCodeOf(fileName: String): Int? = fileName.split("_").getOrNull(2)?.toIntOrNull()

    //Returns the first digit of the versionCode (the ABI bucket), or null
    fun abiPrefix(fileName: String): Int? {
        val code = versionCodeOf(fileName) ?: return null
        return (code / 100_000).takeIf { it > 0 }
    }

    //按 "." 分段做数字比较；tag 允许带前缀 v。无法解析的 tag 一律不算更新，避免误提示
    fun isNewer(tag: String, current: String): Boolean {
        val remote = segments(tag) ?: return false
        val local = segments(current) ?: return false
        for (i in 0 until maxOf(remote.size, local.size)) {
            val r = remote.getOrElse(i) { 0L }
            val l = local.getOrElse(i) { 0L }
            if (r != l) return r > l
        }
        return false
    }

    private fun segments(version: String): List<Long>? {
        val parts = version.trim().removePrefix("v").removePrefix("V").split(".")
        val nums = parts.map { it.takeWhile { c -> c.isDigit() }.toLongOrNull() }
        return if (nums.isEmpty() || nums.any { it == null }) null else nums.map { it!! }
    }
}
