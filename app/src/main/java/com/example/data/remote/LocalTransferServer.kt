package com.example.data.remote

import com.example.data.local.PlaylistEntity
import com.example.data.local.PlaylistType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.io.OutputStream
import java.net.Inet4Address
import java.net.InetAddress
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.net.URI
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Locale
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

data class ImportedPlaylistPayload(
    val type: PlaylistType,
    val name: String,
    val url: String,
    val username: String = "",
    val password: String = "",
    val mac: String = ""
) {
    companion object {
        fun fromEntity(entity: PlaylistEntity): ImportedPlaylistPayload = ImportedPlaylistPayload(
            type = entity.type,
            name = entity.name.trim(),
            url = entity.url.trim(),
            username = entity.username.trim(),
            password = entity.password.trim(),
            mac = entity.macAddress.trim()
        )
    }
}

class LocalTransferServer(
    private val onPayloadReceived: (ImportedPlaylistPayload) -> Unit,
    private val onServerError: (String) -> Unit
) {
    private val running = AtomicBoolean(false)
    private var serverSocket: ServerSocket? = null
    private var acceptThread: Thread? = null
    private var clientExecutor: ExecutorService? = null

    @Volatile
    var token: String = generateToken()
        private set

    @Volatile
    var lanIp: String? = null
        private set

    @Volatile
    var port: Int = 0
        private set

    val baseUrl: String
        get() = lanIp?.let { "http://$it:$port" }.orEmpty()

    val pairingUrl: String
        get() = if (baseUrl.isNotBlank()) {
            "$baseUrl/?token=${URLEncoder.encode(token, StandardCharsets.UTF_8.name())}"
        } else {
            ""
        }

    fun start(): Boolean {
        if (running.get()) return true
        val ip = findLanIpv4Address()
        if (ip == null) {
            onServerError("Yerel Wi-Fi IP adresi bulunamadı. Lütfen cihazı Wi-Fi ağına bağlayın.")
            return false
        }
        token = generateToken()
        lanIp = ip
        val socket = try {
            ServerSocket(DEFAULT_PORT, 16, InetAddress.getByName("0.0.0.0"))
        } catch (_: Throwable) {
            try {
                ServerSocket(0, 16, InetAddress.getByName("0.0.0.0"))
            } catch (t: Throwable) {
                onServerError(t.message ?: "Yerel sunucu başlatılamadı")
                return false
            }
        }
        port = socket.localPort
        serverSocket = socket
        running.set(true)
        val executor = Executors.newFixedThreadPool(4)
        clientExecutor = executor

        acceptThread = Thread {
            while (running.get()) {
                val client = try {
                    socket.accept()
                } catch (_: Throwable) {
                    break
                }
                executor.execute { handleClient(client) }
            }
        }.apply {
            name = "TrioTvQrServer"
            isDaemon = true
            start()
        }
        return true
    }

    fun stop() {
        running.set(false)
        runCatching { serverSocket?.close() }
        serverSocket = null
        runCatching { acceptThread?.interrupt() }
        acceptThread = null
        runCatching { clientExecutor?.shutdownNow() }
        clientExecutor = null
    }

    private fun handleClient(socket: Socket) {
        socket.use { s ->
            runCatching {
                s.soTimeout = SOCKET_TIMEOUT_MS
                val input = BufferedInputStream(s.getInputStream())
                val output = s.getOutputStream()

                val request = readHttpRequest(input) ?: run {
                    writeResponse(output, 400, "Bad Request", "application/json", """{"ok":false,"error":"Geçersiz istek"}""")
                    return
                }

                val path = request.path.substringBefore('?')
                when {
                    request.method == "GET" && (path == "/" || path == "/index.html") -> {
                        writeResponse(output, 200, "OK", "text/html; charset=utf-8", STATIC_BROWSER_HTML)
                    }

                    request.method == "GET" && path == "/api/ping" -> {
                        writeResponse(output, 200, "OK", "application/json", """{"ok":true,"app":"TrioTV"}""")
                    }

                    request.method == "POST" && path == "/api/import" -> {
                        handleImport(request, output)
                    }

                    else -> {
                        writeResponse(output, 404, "Not Found", "application/json", """{"ok":false,"error":"Bulunamadı"}""")
                    }
                }
            }
        }
    }

    private fun handleImport(req: ParsedHttpRequest, output: OutputStream) {
        if (req.bodyTooLarge) {
            writeResponse(output, 413, "Payload Too Large", "application/json", """{"ok":false,"error":"Veri boyutu sınırı aşıldı"}""")
            return
        }
        val json = runCatching { JSONObject(req.body) }.getOrNull() ?: run {
            writeResponse(output, 400, "Bad Request", "application/json", """{"ok":false,"error":"Geçersiz JSON"}""")
            return
        }

        val headerToken = req.headers["x-trio-token"].orEmpty().trim()
        val bodyToken = json.optString("token").trim()
        val candidateToken = if (headerToken.isNotEmpty()) headerToken else bodyToken
        if (!tokensMatch(token, candidateToken)) {
            writeResponse(output, 401, "Unauthorized", "application/json", """{"ok":false,"error":"Eşleştirme kodu hatalı"}""")
            return
        }

        val rawType = json.optString("type").trim().uppercase(Locale.US)
        val type = when (rawType) {
            "M3U" -> PlaylistType.M3U
            "XTREAM" -> PlaylistType.XTREAM
            "STALKER" -> PlaylistType.STALKER
            else -> {
                writeResponse(output, 400, "Bad Request", "application/json", """{"ok":false,"error":"Desteklenmeyen liste türü"}""")
                return
            }
        }

        val rawUrl = json.optString("url").trim()
        if (!isValidHttpUrl(rawUrl)) {
            writeResponse(output, 400, "Bad Request", "application/json", """{"ok":false,"error":"Geçerli bir http/https adresi girin"}""")
            return
        }

        val name = json.optString("name").trim().take(80)
        val username = json.optString("username").trim().take(128)
        val password = json.optString("password").trim().take(128)
        val mac = json.optString("mac").trim().take(32)

        when (type) {
            PlaylistType.XTREAM -> {
                if (username.isBlank() || password.isBlank()) {
                    writeResponse(output, 400, "Bad Request", "application/json", """{"ok":false,"error":"Kullanıcı adı ve şifre gerekli"}""")
                    return
                }
            }
            PlaylistType.STALKER -> {
                if (mac.isBlank()) {
                    writeResponse(output, 400, "Bad Request", "application/json", """{"ok":false,"error":"MAC adresi gerekli"}""")
                    return
                }
            }
            PlaylistType.M3U -> Unit
        }

        val payload = ImportedPlaylistPayload(
            type = type,
            name = name.ifBlank { type.label },
            url = rawUrl,
            username = username,
            password = password,
            mac = mac
        )
        onPayloadReceived(payload)
        writeResponse(output, 200, "OK", "application/json", """{"ok":true,"message":"TV'ye aktarıldı"}""")
    }

    private data class ParsedHttpRequest(
        val method: String,
        val path: String,
        val headers: Map<String, String>,
        val body: String,
        val bodyTooLarge: Boolean
    )

    private fun readHttpRequest(input: BufferedInputStream): ParsedHttpRequest? {
        val headerBuf = ByteArrayOutputStream()
        var matched = 0
        while (headerBuf.size() < MAX_HEADER_BYTES) {
            val b = input.read()
            if (b == -1) return null
            headerBuf.write(b)
            matched = when {
                (matched == 0 || matched == 2) && b == '\r'.code -> matched + 1
                matched == 1 && b == '\n'.code -> 2
                matched == 3 && b == '\n'.code -> 4
                b == '\r'.code -> 1
                else -> 0
            }
            if (matched == 4) break
        }
        if (matched != 4) return null

        val headerText = headerBuf.toString(StandardCharsets.ISO_8859_1.name())
        val lines = headerText.split("\r\n").filter { it.isNotEmpty() }
        if (lines.isEmpty()) return null
        val requestLine = lines.first().split(' ')
        if (requestLine.size < 2) return null
        val method = requestLine[0].uppercase(Locale.US)
        val path = requestLine[1]

        val headers = LinkedHashMap<String, String>()
        for (i in 1 until lines.size) {
            val colon = lines[i].indexOf(':')
            if (colon > 0) {
                val k = lines[i].substring(0, colon).trim().lowercase(Locale.US)
                val v = lines[i].substring(colon + 1).trim()
                headers[k] = v
            }
        }

        val contentLength = headers["content-length"]?.toIntOrNull() ?: 0
        if (contentLength < 0) return null
        if (contentLength > MAX_BODY_BYTES) {
            return ParsedHttpRequest(method, path, headers, "", bodyTooLarge = true)
        }

        val bodyBytes = ByteArray(contentLength)
        var readTotal = 0
        while (readTotal < contentLength) {
            val n = input.read(bodyBytes, readTotal, contentLength - readTotal)
            if (n <= 0) break
            readTotal += n
        }
        val body = String(bodyBytes, 0, readTotal, StandardCharsets.UTF_8)
        return ParsedHttpRequest(method, path, headers, body, bodyTooLarge = false)
    }

    private fun writeResponse(
        output: OutputStream,
        code: Int,
        status: String,
        contentType: String,
        body: String
    ) {
        val bytes = body.toByteArray(StandardCharsets.UTF_8)
        val header = buildString {
            append("HTTP/1.1 ").append(code).append(' ').append(status).append("\r\n")
            append("Content-Type: ").append(contentType).append("\r\n")
            append("Content-Length: ").append(bytes.size).append("\r\n")
            append("Cache-Control: no-store, no-cache\r\n")
            append("X-Content-Type-Options: nosniff\r\n")
            append("Connection: close\r\n\r\n")
        }
        output.write(header.toByteArray(StandardCharsets.ISO_8859_1))
        output.write(bytes)
        output.flush()
    }

    companion object {
        const val DEFAULT_PORT = 8765
        private const val MAX_HEADER_BYTES = 8_192
        private const val MAX_BODY_BYTES = 16_384
        private const val SOCKET_TIMEOUT_MS = 10_000
        private const val TOKEN_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        private const val TOKEN_LENGTH = 10

        fun generateToken(): String {
            val random = SecureRandom()
            val chars = CharArray(TOKEN_LENGTH) {
                TOKEN_ALPHABET[random.nextInt(TOKEN_ALPHABET.length)]
            }
            return String(chars)
        }

        private fun tokensMatch(expected: String, actual: String): Boolean {
            if (expected.isBlank() || actual.isBlank()) return false
            val a = expected.uppercase(Locale.US).toByteArray(StandardCharsets.UTF_8)
            val b = actual.uppercase(Locale.US).toByteArray(StandardCharsets.UTF_8)
            return MessageDigest.isEqual(a, b)
        }

        fun findLanIpv4Address(): String? {
            return runCatching {
                var fallback: String? = null
                val interfaces = NetworkInterface.getNetworkInterfaces() ?: return null
                for (nif in interfaces) {
                    if (!nif.isUp || nif.isLoopback || nif.isVirtual) continue
                    for (addr in nif.inetAddresses) {
                        if (addr !is Inet4Address || addr.isLoopbackAddress) continue
                        val ip = addr.hostAddress ?: continue
                        if (ip.startsWith("192.168.") || ip.startsWith("10.")) {
                            return ip
                        }
                        if (addr.isSiteLocalAddress && fallback == null) {
                            fallback = ip
                        }
                    }
                }
                fallback
            }.getOrNull()
        }

        private val STATIC_BROWSER_HTML = """
            <!doctype html>
            <html lang="tr">
            <head>
            <meta charset="utf-8"/>
            <meta name="viewport" content="width=device-width,initial-scale=1"/>
            <title>Trio TV · Liste Gönder</title>
            <style>
            *{box-sizing:border-box}
            body{margin:0;padding:18px;background:#0B0F17;color:#F5F7FA;font-family:-apple-system,BlinkMacSystemFont,Segoe UI,Roboto,sans-serif}
            .card{max-width:460px;margin:0 auto;background:#121826;border:1px solid #263044;border-radius:18px;padding:18px}
            h1{margin:0 0 4px;font-size:20px;color:#F2B649}
            p.sub{margin:0 0 16px;font-size:13px;color:#9BA6B8}
            .tabs{display:flex;gap:8px;margin-bottom:14px}
            .tab{flex:1;padding:10px 6px;border-radius:12px;border:1px solid #263044;background:#182032;color:#B8C2D4;font-weight:600;cursor:pointer}
            .tab.active{background:#2A2213;border-color:#F2B649;color:#F2B649}
            label{display:block;font-size:12px;color:#9BA6B8;margin:10px 0 4px}
            input{width:100%;padding:11px 12px;border-radius:12px;border:1px solid #2A354B;background:#0E1420;color:#F5F7FA;font-size:14px}
            input:focus{outline:none;border-color:#F2B649}
            .btn{width:100%;margin-top:16px;padding:13px;border:0;border-radius:12px;background:#F2B649;color:#0B0F17;font-size:15px;font-weight:700;cursor:pointer}
            .btn:disabled{opacity:.6}
            .msg{margin-top:12px;font-size:13px;padding:10px;border-radius:10px;display:none}
            .msg.ok{display:block;background:#122B1E;color:#5CE099;border:1px solid #1E5438}
            .msg.err{display:block;background:#2E1618;color:#FF7B85;border:1px solid #63282D}
            .hide{display:none}
            </style>
            </head>
            <body>
            <div class="card">
              <h1>Trio TV · Telefondan Aktar</h1>
              <p class="sub">M3U, Xtream veya Stalker listenizi doğrudan TV'ye gönderin.</p>
              <div class="tabs">
                <button type="button" class="tab active" data-type="M3U">M3U</button>
                <button type="button" class="tab" data-type="XTREAM">Xtream</button>
                <button type="button" class="tab" data-type="STALKER">Stalker</button>
              </div>
              <form id="f">
                <label for="token">Eşleştirme Kodu</label>
                <input id="token" maxlength="16" placeholder="TV ekranındaki kod" required/>
                <label for="name">Liste Adı</label>
                <input id="name" maxlength="80" placeholder="Örn: TV Listem"/>
                <div id="m3uFields">
                  <label for="m3uUrl">M3U Bağlantısı</label>
                  <input id="m3uUrl" placeholder="http://sunucu/get.php?..."/>
                </div>
                <div id="xtreamFields" class="hide">
                  <label for="serverUrl">Sunucu URL</label>
                  <input id="serverUrl" placeholder="http://sunucu:8080"/>
                  <label for="username">Kullanıcı Adı</label>
                  <input id="username" placeholder="Kullanıcı adı"/>
                  <label for="password">Şifre</label>
                  <input id="password" type="password" placeholder="Şifre"/>
                </div>
                <div id="stalkerFields" class="hide">
                  <label for="portalUrl">Portal URL</label>
                  <input id="portalUrl" placeholder="http://portal/c/"/>
                  <label for="mac">MAC Adresi</label>
                  <input id="mac" placeholder="00:1A:79:XX:XX:XX"/>
                </div>
                <button id="sendBtn" class="btn" type="submit">TV'ye Gönder</button>
                <div id="msg" class="msg"></div>
              </form>
            </div>
            <script>
            (function(){
              var currentType='M3U';
              var params=new URLSearchParams(window.location.search);
              var tok=params.get('token');
              if(tok) document.getElementById('token').value=tok;
              var tabs=document.querySelectorAll('.tab');
              var m3u=document.getElementById('m3uFields');
              var xt=document.getElementById('xtreamFields');
              var st=document.getElementById('stalkerFields');
              var msg=document.getElementById('msg');
              function showMsg(text,ok){
                msg.textContent=text;
                msg.className='msg '+(ok?'ok':'err');
              }
              tabs.forEach(function(btn){
                btn.addEventListener('click',function(){
                  currentType=btn.getAttribute('data-type');
                  tabs.forEach(function(b){b.classList.remove('active');});
                  btn.classList.add('active');
                  m3u.classList.toggle('hide',currentType!=='M3U');
                  xt.classList.toggle('hide',currentType!=='XTREAM');
                  st.classList.toggle('hide',currentType!=='STALKER');
                  msg.className='msg';
                });
              });
              document.getElementById('f').addEventListener('submit',function(e){
                e.preventDefault();
                var token=document.getElementById('token').value.trim();
                var name=document.getElementById('name').value.trim();
                var body={type:currentType,name:name,token:token};
                if(currentType==='M3U'){
                  body.url=document.getElementById('m3uUrl').value.trim();
                }else if(currentType==='XTREAM'){
                  body.url=document.getElementById('serverUrl').value.trim();
                  body.username=document.getElementById('username').value.trim();
                  body.password=document.getElementById('password').value;
                }else{
                  body.url=document.getElementById('portalUrl').value.trim();
                  body.mac=document.getElementById('mac').value.trim();
                }
                var sendBtn=document.getElementById('sendBtn');
                sendBtn.disabled=true;
                fetch('/api/import',{
                  method:'POST',
                  headers:{'Content-Type':'application/json','X-Trio-Token':token},
                  body:JSON.stringify(body)
                }).then(function(res){
                  return res.json().then(function(data){return {ok:res.ok,data:data};});
                }).then(function(r){
                  if(r.ok && r.data && r.data.ok){
                    showMsg(r.data.message || "TV'ye aktarıldı!",true);
                  }else{
                    showMsg((r.data && r.data.error) || 'Gönderim başarısız',false);
                  }
                }).catch(function(){
                  showMsg('TV bağlantısı kurulamadı',false);
                }).finally(function(){
                  sendBtn.disabled=false;
                });
              });
            })();
            </script>
            </body>
            </html>
        """.trimIndent()
    }
}

object QrTransferClient {

    private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()

    fun isValidHttpUrl(raw: String): Boolean {
        val trimmed = raw.trim()
        if (!trimmed.startsWith("http://", ignoreCase = true) &&
            !trimmed.startsWith("https://", ignoreCase = true)
        ) return false
        return runCatching {
            val uri = URI(trimmed)
            val host = uri.host
            !host.isNullOrBlank()
        }.getOrDefault(false)
    }

    fun isLocalLanUrl(raw: String): Boolean {
        val trimmed = raw.trim()
        if (!isValidHttpUrl(trimmed)) return false
        return runCatching {
            val host = URI(trimmed).host?.lowercase(Locale.US) ?: return false
            if (host == "localhost" || host == "127.0.0.1" || host.endsWith(".local")) return true
            val parts = host.split('.')
            if (parts.size != 4) return false
            val octets = parts.map { it.toIntOrNull() ?: return false }
            if (octets.any { it !in 0..255 }) return false
            val a = octets[0]
            val b = octets[1]
            when {
                a == 10 -> true
                a == 127 -> true
                a == 169 && b == 254 -> true
                a == 172 && b in 16..31 -> true
                a == 192 && b == 168 -> true
                else -> false
            }
        }.getOrDefault(false)
    }

    fun normalizeBaseUrl(raw: String): String {
        val trimmed = raw.trim()
        val withScheme = if (trimmed.startsWith("http://", ignoreCase = true) ||
            trimmed.startsWith("https://", ignoreCase = true)
        ) {
            trimmed
        } else {
            "http://$trimmed"
        }
        return runCatching {
            val uri = URI(withScheme)
            val portPart = if (uri.port > 0) ":${uri.port}" else ""
            "${uri.scheme.lowercase(Locale.US)}://${uri.host}$portPart"
        }.getOrDefault(withScheme.trimEnd('/'))
    }

    fun parseQrPairingData(raw: String): Pair<String, String>? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return null
        return runCatching {
            val uri = URI(trimmed)
            val scheme = uri.scheme?.lowercase(Locale.US) ?: return null
            if (scheme != "http" && scheme != "https") return null
            val host = uri.host ?: return null
            val portPart = if (uri.port > 0) ":${uri.port}" else ""
            val baseUrl = "$scheme://$host$portPart"
            if (!isLocalLanUrl(baseUrl)) return null
            val query = uri.rawQuery.orEmpty()
            val token = query.split('&')
                .mapNotNull { pair ->
                    val idx = pair.indexOf('=')
                    if (idx <= 0) null
                    else pair.substring(0, idx) to java.net.URLDecoder.decode(
                        pair.substring(idx + 1),
                        StandardCharsets.UTF_8.name()
                    )
                }
                .firstOrNull { it.first == "token" }
                ?.second
                ?.trim()
                .orEmpty()
            if (token.isBlank()) null else baseUrl to token
        }.getOrNull()
    }

    suspend fun pingTv(okHttpClient: OkHttpClient, rawBaseUrl: String): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                val baseUrl = normalizeBaseUrl(rawBaseUrl)
                require(isLocalLanUrl(baseUrl)) { "Yalnızca aynı Wi-Fi ağındaki yerel TV adreslerine bağlanılabilir." }
                val request = Request.Builder()
                    .url("$baseUrl/api/ping")
                    .get()
                    .build()
                okHttpClient.newCall(request).execute().use { resp ->
                    if (!resp.isSuccessful) {
                        throw IllegalStateException("TV yanıt vermedi (${resp.code})")
                    }
                    val body = resp.body?.string().orEmpty()
                    val json = JSONObject(body)
                    require(json.optBoolean("ok", false)) { "TV eşleştirme sunucusu bulunamadı." }
                }
            }
        }

    suspend fun sendPlaylistToTv(
        okHttpClient: OkHttpClient,
        rawBaseUrl: String,
        token: String,
        payload: ImportedPlaylistPayload
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val baseUrl = normalizeBaseUrl(rawBaseUrl)
            require(isLocalLanUrl(baseUrl)) { "Güvenlik nedeniyle yalnızca yerel Wi-Fi adresine gönderim yapılabilir." }
            val cleanToken = token.trim()
            require(cleanToken.isNotEmpty()) { "Eşleştirme kodu gerekli." }
            require(isValidHttpUrl(payload.url)) { "Geçerli bir http:// veya https:// adresi girin." }

            val json = JSONObject().apply {
                put("type", payload.type.name)
                put("name", payload.name.ifBlank { payload.type.label })
                put("url", payload.url.trim())
                put("username", payload.username.trim())
                put("password", payload.password)
                put("mac", payload.mac.trim())
                put("token", cleanToken)
            }

            val request = Request.Builder()
                .url("$baseUrl/api/import")
                .addHeader("X-Trio-Token", cleanToken)
                .post(json.toString().toRequestBody(JSON_MEDIA_TYPE))
                .build()

            okHttpClient.newCall(request).execute().use { resp ->
                val respText = resp.body?.string().orEmpty()
                val respJson = runCatching { JSONObject(respText) }.getOrNull()
                if (!resp.isSuccessful || respJson?.optBoolean("ok") == false) {
                    val errMsg = respJson?.optString("error")?.takeIf { it.isNotBlank() }
                        ?: "Gönderim başarısız (${resp.code})"
                    throw IllegalStateException(errMsg)
                }
                respJson?.optString("message")?.takeIf { it.isNotBlank() } ?: "TV'ye aktarıldı!"
            }
        }
    }
}

private fun isValidHttpUrl(raw: String): Boolean = QrTransferClient.isValidHttpUrl(raw)
