package com.jhsoft.jha.about

/**
 * 版本号比较,按「主.次.修订[-预发布][+构建]」的习惯:开头的 v 去掉,数字段逐个比(缺的当 0),
 * 数字一样时正式版比带预发布后缀的新,两个都带后缀时按点分的各段比(数字按大小,文字按字典序,数字段排在文字段前)。
 * 构建后缀(+ 之后)不参与比较。
 */
object AppVersion {
    fun normalize(v: String): String = v.trim().removePrefix("v").removePrefix("V").trim()

    fun compare(a: String, b: String): Int {
        // CI 发布标签是 build-<序号>,装机版本是 <主.次.修订>-build.<序号>:两边都有构建序号就只比序号,
        // 只有标签一边有序号时标签算更新(它就是比已装版本晚出的那次构建)。否则 build-35 会被当成
        // 版本 0 比 0.5.0 小,永远查不到更新。
        val buildA = ciBuildNumber(a)
        val buildB = ciBuildNumber(b)
        if (buildA != null && buildB != null) return buildA.compareTo(buildB)
        if (isCiTag(a) && buildB == null) return 1
        if (isCiTag(b) && buildA == null) return -1
        val (coreA, preA) = split(a)
        val (coreB, preB) = split(b)
        for (i in 0 until maxOf(coreA.size, coreB.size)) {
            val c = coreA.getOrElse(i) { 0 }.compareTo(coreB.getOrElse(i) { 0 })
            if (c != 0) return c
        }
        return when {
            preA == null && preB == null -> 0
            preA == null -> 1
            preB == null -> -1
            else -> comparePre(preA, preB)
        }
    }

    /** [candidate] 比 [current] 新。 */
    fun isNewer(candidate: String, current: String): Boolean = compare(candidate, current) > 0

    /** 这串是不是 CI 发布标签(build-<序号>)本身。 */
    private fun isCiTag(v: String): Boolean = CI_TAG.matches(normalize(v))

    /** 标签 build-<序号> 或版本名 <x.y.z>-build.<序号> 里的 CI 序号;都没有为 null。 */
    private fun ciBuildNumber(v: String): Int? {
        val s = normalize(v).substringBefore('+')
        CI_TAG.matchEntire(s)?.let { return it.groupValues[1].toIntOrNull() }
        return VERSION_BUILD.find(s)?.groupValues?.get(1)?.toIntOrNull()
    }

    private val CI_TAG = Regex("build-(\\d+)")
    private val VERSION_BUILD = Regex("-build\\.(\\d+)$")

    private fun split(v: String): Pair<List<Int>, String?> {
        val s = normalize(v).substringBefore('+')
        val core = s.substringBefore('-')
        val pre = if ('-' in s) s.substringAfter('-').takeIf { it.isNotEmpty() } else null
        val parts = core.split('.').map { part -> part.takeWhile(Char::isDigit).toIntOrNull() ?: 0 }
        return parts to pre
    }

    private fun comparePre(a: String, b: String): Int {
        val pa = a.split('.')
        val pb = b.split('.')
        for (i in 0 until minOf(pa.size, pb.size)) {
            val na = pa[i].toIntOrNull()
            val nb = pb[i].toIntOrNull()
            val c = when {
                na != null && nb != null -> na.compareTo(nb)
                na != null -> -1
                nb != null -> 1
                else -> pa[i].compareTo(pb[i])
            }
            if (c != 0) return c
        }
        return pa.size.compareTo(pb.size)
    }
}
