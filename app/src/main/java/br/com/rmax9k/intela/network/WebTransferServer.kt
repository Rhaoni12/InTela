package br.com.rmax9k.intela.network

import android.content.Context
import br.com.rmax9k.intela.storage.DownloadSaver
import br.com.rmax9k.intela.storage.ReceivedFileItem
import br.com.rmax9k.intela.ui.theme.SurfaceMode
import br.com.rmax9k.intela.ui.theme.VisualProfile
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.OutputStream
import java.net.ServerSocket
import java.net.Socket
import java.net.URLDecoder
import java.net.URLEncoder
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class WebTransferServer(
    private val context: Context,
    private val port: Int = 8081,
    private val deviceNameProvider: () -> String,
    private val surfaceModeProvider: () -> SurfaceMode,
    private val visualProfileProvider: () -> VisualProfile,
    private val onFileReceivedFromPc: (ReceivedFileItem) -> Unit
) {
    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private var serverSocket: ServerSocket? = null

    @Volatile
    private var running = false

    private val _isRunning = MutableStateFlow(false)
    val isRunning: StateFlow<Boolean> = _isRunning.asStateFlow()

    private val _sharedFiles = MutableStateFlow<List<OutgoingFile>>(emptyList())
    val sharedFiles: StateFlow<List<OutgoingFile>> = _sharedFiles.asStateFlow()

    fun setSharedFiles(files: List<OutgoingFile>) {
        _sharedFiles.value = files
    }

    fun clearSharedFiles() {
        _sharedFiles.value = emptyList()
    }

    fun start() {
        if (running) return
        running = true
        _isRunning.value = true

        scope.launch {
            try {
                val server = ServerSocket(port).apply { reuseAddress = true }
                serverSocket = server
                while (isActive && running) {
                    val client = server.accept()
                    scope.launch { handleClient(client) }
                }
            } catch (_: Exception) {
            } finally {
                running = false
                _isRunning.value = false
            }
        }
    }

    fun stop() {
        running = false
        _isRunning.value = false
        try {
            serverSocket?.close()
        } catch (_: Exception) {
        }
        serverSocket = null
        scope.coroutineContext.cancelChildren()
    }

    private fun handleClient(socket: Socket) {
        socket.use { s ->
            try {
                s.soTimeout = 30_000
                val input = BufferedInputStream(s.getInputStream(), 64 * 1024)
                val output = BufferedOutputStream(s.getOutputStream(), 64 * 1024)

                val requestLine = readAsciiLine(input) ?: return
                val parts = requestLine.split(" ")
                if (parts.size < 2) return
                val method = parts[0]
                val rawPath = parts[1]
                val path = rawPath.substringBefore("?")

                val headers = mutableMapOf<String, String>()
                while (true) {
                    val line = readAsciiLine(input) ?: break
                    if (line.isEmpty()) break
                    val idx = line.indexOf(':')
                    if (idx > 0) {
                        headers[line.substring(0, idx).trim().lowercase()] = line.substring(idx + 1).trim()
                    }
                }

                when {
                    method == "GET" && path == "/" -> {
                        val html = buildHtmlPage().toByteArray(Charsets.UTF_8)
                        writeResponse(output, "200 OK", "text/html; charset=utf-8", html)
                    }
                    method == "GET" && path == "/api/files" -> {
                        val json = buildFilesJson().toByteArray(Charsets.UTF_8)
                        writeResponse(output, "200 OK", "application/json; charset=utf-8", json)
                    }
                    method == "GET" && path.startsWith("/download/") -> {
                        val idx = path.removePrefix("/download/").toIntOrNull()
                        val file = idx?.let { _sharedFiles.value.getOrNull(it) }
                        if (file == null) {
                            writeResponse(output, "404 Not Found", "text/plain", "Not found".toByteArray())
                        } else {
                            streamSingleFile(output, file)
                        }
                    }
                    method == "GET" && path == "/download-all.zip" -> {
                        val files = _sharedFiles.value
                        if (files.isEmpty()) {
                            writeResponse(output, "404 Not Found", "text/plain", "Empty".toByteArray())
                        } else {
                            streamZipAll(output, files)
                        }
                    }
                    method == "POST" && path == "/upload" -> {
                        handleUpload(input, output, headers)
                    }
                    else -> {
                        writeResponse(output, "404 Not Found", "text/plain", "Not found".toByteArray())
                    }
                }
            } catch (_: Exception) {
            }
        }
    }

    private fun handleUpload(
        input: BufferedInputStream,
        output: BufferedOutputStream,
        headers: Map<String, String>
    ) {
        val contentLength = headers["content-length"]?.toLongOrNull() ?: -1L
        val rawName = headers["x-file-name"]?.let { URLDecoder.decode(it, "UTF-8") } ?: "arquivo"
        val rawFolder = headers["x-relative-folder"]?.let { URLDecoder.decode(it, "UTF-8") } ?: ""

        if (contentLength < 0L) {
            writeResponse(output, "400 Bad Request", "text/plain", "Missing Content-Length".toByteArray())
            return
        }

        val target = DownloadSaver.openDownloadStream(context, rawName, rawFolder)
        try {
            target.outputStream.use { fileOut ->
                val buffer = ByteArray(256 * 1024)
                var remaining = contentLength
                while (remaining > 0L) {
                    val toRead = minOf(buffer.size.toLong(), remaining).toInt()
                    val read = input.read(buffer, 0, toRead)
                    if (read == -1) throw IllegalStateException("Upload interrompido")
                    fileOut.write(buffer, 0, read)
                    remaining -= read
                }
            }
            target.finalize()
            onFileReceivedFromPc(
                ReceivedFileItem(
                    name = rawName,
                    sizeBytes = contentLength,
                    uri = target.uri,
                    isFolder = false
                )
            )
            writeResponse(output, "200 OK", "application/json", """{"ok":true}""".toByteArray())
        } catch (_: Throwable) {
            target.abort()
            writeResponse(output, "500 Internal Server Error", "text/plain", "Upload error".toByteArray())
        }
    }

    private fun streamSingleFile(output: BufferedOutputStream, file: OutgoingFile) {
        val encodedName = URLEncoder.encode(file.name, "UTF-8").replace("+", "%20")
        val header = buildString {
            append("HTTP/1.1 200 OK\r\n")
            append("Content-Type: application/octet-stream\r\n")
            if (file.sizeBytes > 0L) append("Content-Length: ${file.sizeBytes}\r\n")
            append("Content-Disposition: attachment; filename=\"$encodedName\"\r\n")
            append("Connection: close\r\n\r\n")
        }
        output.write(header.toByteArray(Charsets.UTF_8))
        context.contentResolver.openInputStream(file.uri)?.use { fileIn ->
            val buf = ByteArray(256 * 1024)
            while (true) {
                val read = fileIn.read(buf)
                if (read == -1) break
                output.write(buf, 0, read)
            }
        }
        output.flush()
    }

    private fun streamZipAll(output: BufferedOutputStream, files: List<OutgoingFile>) {
        val header = buildString {
            append("HTTP/1.1 200 OK\r\n")
            append("Content-Type: application/zip\r\n")
            append("Content-Disposition: attachment; filename=\"InTela_Arquivos.zip\"\r\n")
            append("Connection: close\r\n\r\n")
        }
        output.write(header.toByteArray(Charsets.UTF_8))
        output.flush()

        ZipOutputStream(output).use { zos ->
            zos.setLevel(0)
            val buf = ByteArray(256 * 1024)
            val usedNames = mutableSetOf<String>()
            for (file in files) {
                var entryName = if (file.relativeFolder.isNotBlank()) {
                    "${file.relativeFolder.trim('/')}/${file.name}"
                } else {
                    file.name
                }
                while (!usedNames.add(entryName)) {
                    entryName = "_$entryName"
                }
                zos.putNextEntry(ZipEntry(entryName))
                context.contentResolver.openInputStream(file.uri)?.use { fileIn ->
                    while (true) {
                        val read = fileIn.read(buf)
                        if (read == -1) break
                        zos.write(buf, 0, read)
                    }
                }
                zos.closeEntry()
            }
            zos.finish()
        }
        output.flush()
    }

    private fun writeResponse(output: OutputStream, status: String, contentType: String, body: ByteArray) {
        val header = buildString {
            append("HTTP/1.1 $status\r\n")
            append("Content-Type: $contentType\r\n")
            append("Content-Length: ${body.size}\r\n")
            append("Cache-Control: no-store\r\n")
            append("Connection: close\r\n\r\n")
        }
        output.write(header.toByteArray(Charsets.UTF_8))
        output.write(body)
        output.flush()
    }

    private fun readAsciiLine(input: BufferedInputStream): String? {
        val sb = StringBuilder()
        while (true) {
            val b = input.read()
            if (b == -1) return if (sb.isEmpty()) null else sb.toString()
            if (b == '\n'.code) break
            if (b != '\r'.code) sb.append(b.toChar())
        }
        return sb.toString()
    }

    private fun buildFilesJson(): String {
        val items = _sharedFiles.value.mapIndexed { i, f ->
            val safeName = escapeJson(f.name)
            val safeFolder = escapeJson(f.relativeFolder)
            val sizeLabel = escapeJson(NetworkUtils.formatBytes(f.sizeBytes))
            """{"index":$i,"name":"$safeName","folder":"$safeFolder","size":"$sizeLabel"}"""
        }
        return "[${items.joinToString(",")}]"
    }

    private fun escapeJson(s: String): String =
        s.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", " ").replace("\r", "")

    private fun escapeHtml(s: String): String =
        s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")

    private fun toHex(color: androidx.compose.ui.graphics.Color): String {
        val r = (color.red * 255).toInt().coerceIn(0, 255)
        val g = (color.green * 255).toInt().coerceIn(0, 255)
        val b = (color.blue * 255).toInt().coerceIn(0, 255)
        return String.format("#%02X%02X%02X", r, g, b)
    }

    private fun buildHtmlPage(): String {
        val mode = surfaceModeProvider()
        val profile = visualProfileProvider()
        val primary = toHex(profile.swatchColor)
        val palette = when (mode) {
            SurfaceMode.LIGHT -> arrayOf("#F4F6F9", "#111827", "#FFFFFF", "rgba(233,237,244,0.62)", "#4B5563", "rgba(209,213,219,0.7)", "#FFFFFF")
            SurfaceMode.DARK -> arrayOf("#12151C", "#F1F5F9", "#1B202B", "rgba(36,43,56,0.52)", "#94A3B8", "rgba(51,65,85,0.65)", "#0B0E14")
            SurfaceMode.PURE_DARK -> arrayOf("#000000", "#F8FAFC", "#0D0F14", "rgba(22,25,34,0.65)", "#94A3B8", "rgba(39,44,56,0.7)", "#000000")
        }
        val bg = palette[0]
        val onBg = palette[1]
        val surface = palette[2]
        val panelBg = palette[3]
        val onMuted = palette[4]
        val outline = palette[5]
        val onPrimary = palette[6]
        val deviceName = escapeHtml(deviceNameProvider())
        val freeSpace = escapeHtml(NetworkUtils.formatBytes(NetworkUtils.getFreeSpaceBytes()))

        return """<!DOCTYPE html>
<html lang="pt-BR">
<head>
<meta charset="UTF-8" />
<meta name="viewport" content="width=device-width, initial-scale=1.0" />
<title>InTela — $deviceName</title>
<style>
  :root {
    --primary: $primary;
    --on-primary: $onPrimary;
    --bg: $bg;
    --on-bg: $onBg;
    --surface: $surface;
    --panel: $panelBg;
    --muted: $onMuted;
    --outline: $outline;
  }
  * { box-sizing: border-box; margin: 0; padding: 0; font-family: -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, sans-serif; }
  body { background: var(--bg); color: var(--on-bg); min-height: 100vh; padding: 22px 28px; display: flex; flex-direction: column; gap: 20px; }
  header { display: flex; flex-direction: column; align-items: center; gap: 8px; }
  .logo { font-size: 28px; letter-spacing: 0.4px; }
  .logo .in { color: var(--primary); font-weight: 700; }
  .logo .tela { opacity: 0.88; font-weight: 400; }
  .pill { display: inline-flex; align-items: center; gap: 8px; background: var(--surface); border: 1px solid var(--outline); border-radius: 999px; padding: 6px 16px; font-size: 13px; font-weight: 500; }
  .dot { width: 8px; height: 8px; border-radius: 50%; background: var(--primary); }
  main { flex: 1; display: grid; grid-template-columns: 1fr 1fr; gap: 20px; max-width: 1180px; width: 100%; margin: 0 auto; }
  @media (max-width: 780px) { main { grid-template-columns: 1fr; } }
  .bento { background: var(--panel); border: 1px solid var(--outline); border-radius: 20px; padding: 20px; display: flex; flex-direction: column; gap: 14px; }
  .bento-title { color: var(--muted); font-size: 13px; font-weight: 700; }
  .dropzone { border: 1.5px dashed var(--outline); background: var(--surface); border-radius: 16px; padding: 28px 18px; text-align: center; display: flex; flex-direction: column; align-items: center; gap: 12px; transition: border-color .2s, background .2s; }
  .dropzone.drag { border-color: var(--primary); }
  .dropzone p { color: var(--muted); font-size: 13px; }
  .btn-row { display: flex; gap: 10px; flex-wrap: wrap; justify-content: center; }
  .btn { border: 1px solid var(--outline); background: var(--surface); color: var(--on-bg); padding: 10px 16px; border-radius: 12px; font-size: 13px; font-weight: 600; cursor: pointer; text-decoration: none; display: inline-flex; align-items: center; gap: 6px; }
  .btn.primary { background: var(--primary); color: var(--on-primary); border-color: transparent; }
  .btn:hover { opacity: 0.92; }
  .card { background: var(--surface); border: 1px solid var(--outline); border-radius: 16px; padding: 14px 16px; display: flex; align-items: center; justify-content: space-between; gap: 12px; }
  .card-info { min-width: 0; flex: 1; }
  .card-name { font-size: 14px; font-weight: 600; white-space: nowrap; overflow: hidden; text-overflow: ellipsis; }
  .card-sub { font-size: 12px; color: var(--muted); margin-top: 2px; }
  .progress-wrap { display: none; flex-direction: column; gap: 8px; }
  .bar-bg { width: 100%; height: 8px; border-radius: 999px; background: var(--outline); overflow: hidden; }
  .bar-fill { height: 100%; width: 0%; background: var(--primary); border-radius: 999px; transition: width .12s; }
  .list { display: flex; flex-direction: column; gap: 10px; }
  .empty { text-align: center; color: var(--muted); font-size: 13px; padding: 28px 10px; }
</style>
</head>
<body>
  <header>
    <div class="logo"><span class="in">In</span><span class="tela">Tela</span></div>
    <div class="pill"><span class="dot"></span><span>$deviceName • $freeSpace livres</span></div>
  </header>

  <main>
    <section class="bento">
      <div class="bento-title">Enviar do PC para $deviceName</div>
      <div id="dropzone" class="dropzone">
        <strong>Arraste arquivos ou pastas aqui</strong>
        <p>Os arquivos serão salvos diretamente na pasta Download do aparelho.</p>
        <div class="btn-row">
          <button class="btn primary" onclick="document.getElementById('fileInput').click()">Selecionar arquivos</button>
          <button class="btn" onclick="document.getElementById('folderInput').click()">Selecionar pasta</button>
        </div>
        <input id="fileInput" type="file" multiple hidden />
        <input id="folderInput" type="file" webkitdirectory directory multiple hidden />
      </div>

      <div id="progressCard" class="card progress-wrap">
        <div style="display:flex;justify-content:space-between;width:100%;font-size:13px;font-weight:600;">
          <span id="progressLabel">Enviando...</span>
          <span id="progressSpeed" style="color:var(--primary)">0.0 MB/s</span>
        </div>
        <div class="bar-bg"><div id="barFill" class="bar-fill"></div></div>
        <div id="progressSub" class="card-sub"></div>
      </div>
    </section>

    <section class="bento">
      <div style="display:flex;justify-content:space-between;align-items:center;">
        <div class="bento-title">Disponíveis para baixar no PC</div>
        <a id="zipAllBtn" href="/download-all.zip" class="btn primary" style="display:none;padding:7px 12px;font-size:12px;">Baixar tudo (.zip)</a>
      </div>
      <div id="filesList" class="list">
        <div class="empty">Selecione arquivos ou uma pasta no app InTela para aparecerem aqui.</div>
      </div>
    </section>
  </main>

<script>
const dz = document.getElementById('dropzone');
const fileInput = document.getElementById('fileInput');
const folderInput = document.getElementById('folderInput');
const pCard = document.getElementById('progressCard');
const pLabel = document.getElementById('progressLabel');
const pSpeed = document.getElementById('progressSpeed');
const pSub = document.getElementById('progressSub');
const barFill = document.getElementById('barFill');

['dragenter','dragover'].forEach(ev => dz.addEventListener(ev, e => { e.preventDefault(); dz.classList.add('drag'); }));
['dragleave','drop'].forEach(ev => dz.addEventListener(ev, e => { e.preventDefault(); dz.classList.remove('drag'); }));
dz.addEventListener('drop', e => { if (e.dataTransfer.files.length) uploadList(Array.from(e.dataTransfer.files)); });
fileInput.addEventListener('change', () => { if (fileInput.files.length) uploadList(Array.from(fileInput.files)); fileInput.value = ''; });
folderInput.addEventListener('change', () => { if (folderInput.files.length) uploadList(Array.from(folderInput.files)); folderInput.value = ''; });

async function uploadList(files) {
  pCard.style.display = 'flex';
  const totalBytes = files.reduce((a, f) => a + f.size, 0);
  let sentBytes = 0;
  const started = Date.now();

  for (let i = 0; i < files.length; i++) {
    const f = files[i];
    const rel = f.webkitRelativePath ? f.webkitRelativePath.split('/').slice(0, -1).join('/') : '';
    pLabel.textContent = (i + 1) + '/' + files.length + ' • ' + f.name;
    await uploadSingle(f, rel, loaded => {
      const current = sentBytes + loaded;
      const pct = totalBytes > 0 ? Math.min(100, Math.round((current / totalBytes) * 100)) : 100;
      const sec = Math.max(0.1, (Date.now() - started) / 1000);
      barFill.style.width = pct + '%';
      pSpeed.textContent = ((current / 1048576) / sec).toFixed(1) + ' MB/s';
      pSub.textContent = pct + '% concluído';
    });
    sentBytes += f.size;
  }
  pLabel.textContent = 'Envio concluído (' + files.length + ' arquivo(s))';
  barFill.style.width = '100%';
}

function uploadSingle(file, folder, onProgress) {
  return new Promise((resolve, reject) => {
    const xhr = new XMLHttpRequest();
    xhr.open('POST', '/upload');
    xhr.setRequestHeader('X-File-Name', encodeURIComponent(file.name));
    xhr.setRequestHeader('X-Relative-Folder', encodeURIComponent(folder));
    xhr.upload.onprogress = e => { if (e.lengthComputable) onProgress(e.loaded); };
    xhr.onload = () => xhr.status >= 200 && xhr.status < 300 ? resolve() : reject();
    xhr.onerror = reject;
    xhr.send(file);
  });
}

async function refreshSharedFiles() {
  try {
    const res = await fetch('/api/files');
    const list = await res.json();
    const container = document.getElementById('filesList');
    const zipBtn = document.getElementById('zipAllBtn');
    if (!list.length) {
      zipBtn.style.display = 'none';
      container.innerHTML = '<div class="empty">Selecione arquivos ou uma pasta no app InTela para aparecerem aqui.</div>';
      return;
    }
    zipBtn.style.display = list.length > 1 ? 'inline-flex' : 'none';
    container.innerHTML = list.map(function(item) {
      var sub = (item.folder ? item.folder + ' • ' : '') + item.size;
      return '<div class="card">' +
        '<div class="card-info">' +
          '<div class="card-name">' + item.name + '</div>' +
          '<div class="card-sub">' + sub + '</div>' +
        '</div>' +
        '<a class="btn" href="/download/' + item.index + '">Baixar</a>' +
      '</div>';
    }).join('');
  } catch (_) {}
}

refreshSharedFiles();
setInterval(refreshSharedFiles, 2500);
</script>
</body>
</html>"""
    }
}
