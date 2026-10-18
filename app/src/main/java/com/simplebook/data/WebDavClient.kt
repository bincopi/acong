package com.simplebook.data

import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.util.Base64

data class WebDavConfig(
    val serverUrl: String,
    val username: String,
    val password: String,
    val remotePath: String = "xiaocong/ledger-backup.json"
) {
    val isValid: Boolean
        get() = serverUrl.isNotBlank() && username.isNotBlank() && password.isNotBlank()
}

/**
 * 极简 WebDAV 客户端（只用到 PUT / GET / MKCOL），走 HttpURLConnection，不引入第三方库。
 * 适用于坚果云、Nextcloud 这类支持 WebDAV 的网盘。
 */
object WebDavClient {

    fun test(config: WebDavConfig): Result<Unit> = runCatching {
        val base = baseUrl(config)
        val connection = open(config, base + "xiaocong/", "MKCOL")
        val code = connection.responseCode
        // 201 新建成功 / 405 已存在 / 301 重定向 / 409 冲突，都说明地址和认证是通的
        if (code !in listOf(200, 201, 204, 301, 405, 409)) {
            throw IOException("HTTP $code（检查地址、账号和应用密码）")
        }
    }

    fun upload(config: WebDavConfig, content: String): Result<Unit> = runCatching {
        val base = baseUrl(config)
        val path = config.remotePath.trim().trimStart('/')
        ensureCollections(config, base, path.substringBeforeLast('/', ""))

        val connection = open(config, base + path, "PUT")
        connection.doOutput = true
        connection.setRequestProperty("Content-Type", "application/json; charset=utf-8")
        connection.outputStream.use { it.write(content.toByteArray(Charsets.UTF_8)) }
        check(connection)
    }

    fun download(config: WebDavConfig): Result<String> = runCatching {
        val base = baseUrl(config)
        val path = config.remotePath.trim().trimStart('/')
        val connection = open(config, base + path, "GET")
        check(connection)
        connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
    }

    private fun baseUrl(config: WebDavConfig): String =
        config.serverUrl.trim().trimEnd('/') + "/"

    private fun ensureCollections(config: WebDavConfig, base: String, dir: String) {
        if (dir.isBlank()) return
        var accumulated = ""
        dir.split('/').filter { it.isNotBlank() }.forEach { part ->
            accumulated = if (accumulated.isEmpty()) part else "$accumulated/$part"
            val connection = open(config, base + accumulated + "/", "MKCOL")
            val code = connection.responseCode
            if (code !in listOf(200, 201, 204, 301, 405, 409)) {
                throw IOException("创建目录失败：HTTP $code")
            }
        }
    }

    private fun open(config: WebDavConfig, url: String, method: String): HttpURLConnection {
        val connection = URL(url).openConnection() as HttpURLConnection
        connection.requestMethod = method
        connection.connectTimeout = 15_000
        connection.readTimeout = 20_000
        connection.instanceFollowRedirects = true
        connection.useCaches = false
        connection.setRequestProperty("User-Agent", "XiaoCong/0.5")
        val credential = Base64.getEncoder()
            .encodeToString("${config.username}:${config.password}".toByteArray(Charsets.UTF_8))
        connection.setRequestProperty("Authorization", "Basic $credential")
        return connection
    }

    private fun check(connection: HttpURLConnection) {
        val code = connection.responseCode
        if (code !in 200..299) {
            val body = connection.errorStream?.bufferedReader()?.use { it.readText() }.orEmpty()
            throw IOException("HTTP $code${if (body.isBlank()) "" else "：" + body.take(120)}")
        }
    }
}
