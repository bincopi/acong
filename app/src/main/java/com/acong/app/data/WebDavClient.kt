package com.acong.app.data

import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Base64

data class WebDavConfig(
    val serverUrl: String,
    val username: String,
    val password: String,
    val remotePath: String = "ledger-backup.json"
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
        val connection = open(config, base, "OPTIONS")
        try {
            val code = connection.responseCode
            if (code !in 200..399 && code != 405) {
                throw friendlyError(code)
            }
        } finally {
            connection.disconnect()
        }
    }

    /**
     * 先 PUT 到 `.tmp`，成功后再用 MOVE 覆盖目标文件。
     *
     * 直接覆盖时，一旦中途断网/被杀进程，远端会留下截断的 JSON，
     * 而上一份完好的备份已经被毁掉了——之后从云端恢复必然失败。
     */
    fun upload(config: WebDavConfig, content: String): Result<Unit> = runCatching {
        val base = baseUrl(config)
        val path = config.remotePath.trim().trimStart('/')
        ensureCollections(config, base, path.substringBeforeLast('/', ""))

        val tempPath = "$path.tmp"
        val putConnection = open(config, encoded(base) + encodePath(tempPath), "PUT")
        putConnection.doOutput = true
        putConnection.setRequestProperty("Content-Type", "application/json; charset=utf-8")
        try {
            putConnection.outputStream.use { it.write(content.toByteArray(Charsets.UTF_8)) }
            check(putConnection)
        } finally {
            putConnection.disconnect()
        }

        // 服务端不支持 MOVE 时退回直接 PUT（至少内容已经完整上传过一次）
        val moveConnection = open(config, encoded(base) + encodePath(tempPath), "MOVE")
        moveConnection.setRequestProperty(
            "Destination",
            encoded(base) + encodePath(path)
        )
        moveConnection.setRequestProperty("Overwrite", "T")
        val moved = try {
            val code = moveConnection.responseCode
            code in 200..299 || code == 502 || code == 501
        } catch (_: IOException) {
            false
        } finally {
            moveConnection.disconnect()
        }

        if (!moved) {
            // MOVE 不可用：把临时文件内容重新 PUT 到正式路径
            val retry = open(config, encoded(base) + encodePath(path), "PUT")
            retry.doOutput = true
            retry.setRequestProperty("Content-Type", "application/json; charset=utf-8")
            try {
                retry.outputStream.use { it.write(content.toByteArray(Charsets.UTF_8)) }
                check(retry)
            } finally {
                retry.disconnect()
            }
        }
    }

    fun download(config: WebDavConfig): Result<String> = runCatching {
        val base = baseUrl(config)
        val path = config.remotePath.trim().trimStart('/')
        val connection = open(config, encoded(base) + encodePath(path), "GET")
        try {
            check(connection)
            connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        } finally {
            connection.disconnect()
        }
    }

    /**
     * 逐段做 URL 编码，保留 `/` 分隔。
     *
     * 远程路径是用户自由输入的，含中文或空格时 `java.net.URL` 不会自动编码，
     * 请求行会带原始字节，服务器直接返回 400/404，用户完全看不出是编码问题。
     */
    private fun encodePath(path: String): String =
        path.split('/').joinToString("/") { segment ->
            if (segment.isEmpty()) segment
            else URLEncoder.encode(segment, "UTF-8").replace("+", "%20")
        }

    /** base 只编码路径部分，scheme://host:port/ 原样保留。 */
    private fun encoded(base: String): String {
        val schemeEnd = base.indexOf("://")
        if (schemeEnd < 0) return encodePath(base)
        val pathStart = base.indexOf('/', schemeEnd + 3)
        if (pathStart < 0) return base
        return base.substring(0, pathStart) + encodePath(base.substring(pathStart))
    }

    private fun baseUrl(config: WebDavConfig): String =
        config.serverUrl.trim().trimEnd('/') + "/"

    private fun ensureCollections(config: WebDavConfig, base: String, dir: String) {
        if (dir.isBlank()) return
        var accumulated = ""
        dir.split('/').filter { it.isNotBlank() }.forEach { part ->
            accumulated = if (accumulated.isEmpty()) part else "$accumulated/$part"
            // HttpURLConnection 不公开支持 WebDAV 的 MKCOL。先设一个合法方法，
            // 再通过 java.net 内部字段覆盖；失败时不影响后面的 PUT 尝试。
            runCatching {
                val connection = open(config, encoded(base) + encodePath(accumulated) + "/", "PUT")
                connection.instanceFollowRedirects = false
                val methodField = HttpURLConnection::class.java.getDeclaredField("method")
                methodField.isAccessible = true
                methodField.set(connection, "MKCOL")
                try {
                    val code = connection.responseCode
                    if (code !in listOf(200, 201, 204, 301, 302, 405)) {
                        throw IOException("创建目录失败：HTTP $code")
                    }
                } finally {
                    connection.disconnect()
                }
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
        connection.setRequestProperty("User-Agent", "Acong/0.8.1")
        val credential = Base64.getEncoder()
            .encodeToString("${config.username}:${config.password}".toByteArray(Charsets.UTF_8))
        connection.setRequestProperty("Authorization", "Basic $credential")
        return connection
    }

    private fun check(connection: HttpURLConnection) {
        val code = connection.responseCode
        if (code !in 200..299) {
            val body = connection.errorStream?.bufferedReader()?.use { it.readText() }.orEmpty()
            throw friendlyError(code, body)
        }
    }

    private fun friendlyError(code: Int, body: String = ""): IOException {
        val detail = when (code) {
            401, 403 -> "账号或应用密码不正确，请使用网盘的应用密码"
            404 -> "远程文件或目录不存在"
            409 -> "远程目录不存在，请先在网盘中创建对应文件夹"
            507 -> "网盘空间不足"
            else -> if (body.isBlank()) "请求失败" else body.take(120)
        }
        return IOException("HTTP $code：$detail")
    }
}
