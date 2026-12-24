package com.prbot

import android.app.*
import android.content.Context
import android.content.Intent
import android.os.*
import android.webkit.*
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import org.json.JSONArray
import org.json.JSONObject
import kotlin.random.Random

// =====================================================================
// MAIN ACTIVITY
// =====================================================================
class MainActivity : AppCompatActivity() {
    private lateinit var webPr: WebView
    private lateinit var webIg: WebView
    private lateinit var tvStatus: android.widget.TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        webPr = findViewById(R.id.webPr)
        webIg = findViewById(R.id.webIg)
        tvStatus = findViewById(R.id.tvStatus)

        setupWebViews()

        findViewById<android.widget.Button>(R.id.btnStart).setOnClickListener {
            ContextCompat.startForegroundService(this, Intent(this, BotService::class.java))
            tvStatus.text = "Status: RUNNING"
        }
        findViewById<android.widget.Button>(R.id.btnStop).setOnClickListener {
            stopService(Intent(this, BotService::class.java))
            tvStatus.text = "Status: STOPPED"
        }
        findViewById<android.widget.Button>(R.id.btnLogin).setOnClickListener {
            webPr.loadUrl("https://pr.social/dashboard")
        }

        webPr.loadUrl("https://pr.social/tasks?net=instagram")
    }

    private fun setupWebViews() {
        val ua = "Mozilla/5.0 (Linux; Android 13; Pixel 7) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Mobile Safari/537.36"
        fun init(w: WebView) {
            w.settings.javaScriptEnabled = true
            w.settings.domStorageEnabled = true
            w.settings.databaseEnabled = true
            w.settings.userAgentString = ua
            CookieManager.getInstance().setAcceptCookie(true)
            CookieManager.getInstance().setAcceptThirdPartyCookies(w, true)
            w.webViewClient = WebViewClient()
        }
        init(webPr); init(webIg)
    }
}

// =====================================================================
// BOT SERVICE
// =====================================================================
class BotService : Service() {
    private lateinit var webPr: WebView
    private lateinit var webIg: WebView
    private val handler = Handler(Looper.getMainLooper())
    private var running = false
    private var taskCount = 0
    private var emptyCount = 0

    override fun onCreate() {
        super.onCreate()
        startForeground(1, buildNotification("Bot berjalan"))
        webPr = WebView(this).apply { initWeb() }
        webIg = WebView(this).apply { initWeb() }
    }

    private fun WebView.initWeb() {
        settings.javaScriptEnabled = true
        settings.domStorageEnabled = true
        settings.userAgentString = "Mozilla/5.0 (Linux; Android 13; Pixel 7) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Mobile Safari/537.36"
        CookieManager.getInstance().setAcceptCookie(true)
        CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
        webViewClient = WebViewClient()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (!running) {
            running = true
            webPr.loadUrl("https://pr.social/tasks?net=instagram")
            handler.postDelayed({ scan() }, 4000)
        }
        return START_STICKY
    }

    private fun scan() {
        if (!running) return
        eval(webPr, JS_SCAN_TASKS) { raw ->
            try {
                val arr = JSONArray(raw.replace("\\\"", "\""))
                val candidates = mutableListOf<JSONObject>()
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    if (o.getString("platform") == "instagram") candidates.add(o)
                }
                if (candidates.isEmpty()) {
                    emptyCount++
                    log("Tugas kosong (#$emptyCount)")
                    handler.postDelayed({ scan() }, 15000L)
                    return@eval
                }
                emptyCount = 0
                val task = candidates.maxByOrNull { it.getDouble("reward") }!!
                clickTask(task)
            } catch (e: Exception) {
                log("Scan err: ${e.message}")
                handler.postDelayed({ scan() }, 10000L)
            }
        }
    }

    private fun clickTask(task: JSONObject) {
        val js = JS_CLICK_TASK.replace("__ACC__", task.getString("account"))
        eval(webPr, js) { res ->
            if (res == "CLICKED") handler.postDelayed({ waitModal() }, 1200)
            else handler.postDelayed({ scan() }, 3000)
        }
    }

    private fun waitModal(retry: Int = 0) {
        if (!running) return
        if (retry > 15) { closeAndNext(); return }
        eval(webPr, JS_CHECK_START) { state ->
            when {
                state == "EXHAUSTED" -> { log("Tugas habis"); closeAndNext() }
                state.startsWith("COOLDOWN") -> {
                    log("Cooldown: $state")
                    handler.postDelayed({ waitModal(retry) }, 1000)
                }
                state == "READY" -> {
                    eval(webPr, JS_CLICK_START) { r ->
                        if (r == "CLICKED") {
                            taskCount++
                            log("Klik Mulai #$taskCount")
                            handler.postDelayed({ extractAndGo() }, 1800)
                        } else closeAndNext()
                    }
                }
                else -> handler.postDelayed({ waitModal(retry + 1) }, 800)
            }
        }
    }

    private fun extractAndGo() {
        eval(webPr, JS_EXTRACT) { raw ->
            try {
                val o = JSONObject(raw.replace("\\\"", "\""))
                val url = o.optString("url", "")
                if (url.isEmpty()) { closeAndNext(); return@eval }
                log("Buka $url")
                webIg.loadUrl(url)
                handler.postDelayed({ doIg(0) }, 5000)
            } catch (e: Exception) { closeAndNext() }
        }
    }

    private fun doIg(retry: Int) {
        if (!running) return
        if (retry > 15) { returnToPr(); return }
        eval(webIg, JS_IG_CHECK) { loggedOut ->
            if (loggedOut == "YES") {
                log("Sesi IG expired, berhenti")
                stopSelf()
                return@eval
            }
            eval(webIg, JS_IG_FOLLOW) { r ->
                if (r == "CLICKED") {
                    log("Follow OK")
                    handler.postDelayed({ returnToPr() }, 2500)
                } else {
                    handler.postDelayed({ doIg(retry + 1) }, 2000)
                }
            }
        }
    }

    private fun returnToPr() {
        webPr.loadUrl("https://pr.social/tasks?net=instagram")
        handler.postDelayed({ clickPeriksa(0) }, 4000)
    }

    private fun clickPeriksa(retry: Int) {
        if (!running) return
        if (retry > 15) { closeAndNext(); return }
        eval(webPr, JS_CHECK_SUBMITTED) { sub ->
            if (sub == "YES") {
                log("Sedang ditinjau ✅")
                closeAndNext()
            } else {
                eval(webPr, JS_CLICK_PERIKSA) { _ ->
                    handler.postDelayed({ clickPeriksa(retry + 1) }, 2000)
                }
            }
        }
    }

    private fun closeAndNext() {
        eval(webPr, JS_CLOSE, null)
        val wait = Random.nextInt(20, 31) * 1000L
        log("Jeda ${wait/1000} detik")
        handler.postDelayed({ scan() }, wait)
    }

    private fun eval(w: WebView, js: String, cb: ((String) -> Unit)?) {
        w.evaluateJavascript(js) { raw ->
            val clean = raw?.trim()?.trim('"') ?: ""
            cb?.invoke(clean)
        }
    }

    private fun log(msg: String) {
        val t = java.text.SimpleDateFormat("HH:mm:ss", java.util.Locale.getDefault()).format(java.util.Date())
        val p = getSharedPreferences("log", Context.MODE_PRIVATE)
        val old = p.getString("last", "") ?: ""
        p.edit().putString("last", "$old\n[$t] $msg").apply()
        startForeground(1, buildNotification(msg))
    }

    private fun buildNotification(text: String): Notification {
        val ch = "bot"
        val nm = getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= 26) {
            nm.createNotificationChannel(NotificationChannel(ch, "Bot", NotificationManager.IMPORTANCE_LOW))
        }
        return NotificationCompat.Builder(this, ch)
            .setContentTitle("PR Bot")
            .setContentText(text)
            .setSmallIcon(android.R.drawable.ic_menu_manage)
            .build()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        const val JS_SCAN_TASKS = """
            (function() {
              const seen = new Set(), res = [];
              document.querySelectorAll('div, li, article').forEach(el => {
                const t = (el.innerText || '').trim();
                if (t.length > 300) return;
                if (!/Instagram/i.test(t)) return;
                if (!/Ikuti|Sukai|Komentar/i.test(t)) return;
                const acc = (t.match(/@[a-zA-Z0-9._]+/) || [''])[0];
                const rew = (t.match(/\\$[0-9.]+/) || ['$0'])[0].replace('$','');
                if (seen.has(acc)) return; seen.add(acc);
                const act = /Ikuti/i.test(t) ? 'follow' : /Sukai/i.test(t) ? 'like' : 'comment';
                res.push({ account: acc, reward: parseFloat(rew), action: act, platform: 'instagram' });
              });
              return JSON.stringify(res);
            })()
        """

        const val JS_CLICK_TASK = """
            (function() {
              const rows = [...document.querySelectorAll('div, li, article')];
              for (const el of rows) {
                if ((el.innerText || '').includes('__ACC__') && el.innerText.length < 300) {
                  el.click(); return 'CLICKED';
                }
              }
              return 'NOT_FOUND';
            })()
        """

        const val JS_CHECK_START = """
            (function() {
              const txt = document.body.innerText || '';
              if (/teks komentar habis/i.test(txt)) return 'EXHAUSTED';
              const btn = [...document.querySelectorAll('button')].find(b => /^Mulai\\b/i.test((b.innerText||'').trim()));
              if (!btn) return 'NO_BUTTON';
              const t = (btn.innerText||'').trim();
              if (/Mulai dalam/i.test(t) || btn.disabled) return 'COOLDOWN:' + t;
              return 'READY';
            })()
        """

        const val JS_CLICK_START = """
            (function() {
              const btn = [...document.querySelectorAll('button')].find(b => /^Mulai\\b/i.test((b.innerText||'').trim()));
              if (!btn) return 'NO_BUTTON';
              btn.click(); return 'CLICKED';
            })()
        """

        const val JS_EXTRACT = """
            (function() {
              const link = [...document.querySelectorAll('a[href*="instagram.com"]')].find(a => a.offsetParent !== null);
              return JSON.stringify({ url: link ? link.href : '' });
            })()
        """

        const val JS_IG_CHECK = """
            (function() {
              if (/accounts\\/login/i.test(location.href)) return 'YES';
              if (/log in to instagram/i.test(document.body.innerText||'')) return 'YES';
              return 'NO';
            })()
        """

        const val JS_IG_FOLLOW = """
            (function() {
              const btn = [...document.querySelectorAll('button, div[role="button"]')]
                .find(b => /^(follow|ikuti)$/i.test((b.innerText||'').trim()));
              if (!btn) return 'NO_FOLLOW';
              btn.click(); return 'CLICKED';
            })()
        """

        const val JS_CHECK_SUBMITTED = """
            (function() {
              return /sedang ditinjau|dikirim untuk ditinjau/i.test(document.body.innerText||'') ? 'YES' : 'NO';
            })()
        """

        const val JS_CLICK_PERIKSA = """
            (function() {
              const btn = [...document.querySelectorAll('button')]
                .find(b => /periksa follow saya/i.test((b.innerText||'').trim()));
              if (!btn) return 'NO_BTN';
              btn.click(); return 'CLICKED';
            })()
        """

        const val JS_CLOSE = """
            (function() {
              const btn = [...document.querySelectorAll('button')]
                .find(b => /close|tutup/i.test((b.getAttribute('aria-label')||'') + (b.innerText||'')) || (b.innerText||'').trim() === '✕');
              if (btn) btn.click();
              return 'DONE';
            })()
        """
    }
}
