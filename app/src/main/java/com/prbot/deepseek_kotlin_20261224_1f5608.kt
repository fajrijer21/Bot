package com.prbot

import android.app.*
import android.content.*
import android.os.*
import android.view.View
import android.webkit.*
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import org.json.JSONArray
import org.json.JSONObject
import kotlin.random.Random

class MainActivity : AppCompatActivity() {
    private lateinit var webPr: WebView
    private lateinit var webIg: WebView
    private lateinit var webLogin: WebView
    private lateinit var loginOverlay: FrameLayout
    private lateinit var pageBeranda: View
    private lateinit var pageDaftar: View
    private lateinit var pageAkun: View
    private lateinit var pageAtur: View
    private lateinit var pageProfil: View
    private lateinit var tvStatusBot: TextView
    private lateinit var tvLiveLog: TextView
    private lateinit var tvBalance: TextView
    private lateinit var tvTodayReward: TextView
    private lateinit var tvTodayCount: TextView
    private lateinit var tvStatFollow: TextView
    private lateinit var tvStatLike: TextView
    private lateinit var tvStatComment: TextView
    private lateinit var tvProfilSaldo: TextView
    private lateinit var activityContainer: LinearLayout
    private lateinit var taskListContainer: LinearLayout
    private lateinit var accountListContainer: LinearLayout

    private val platforms = arrayOf("Instagram", "TikTok", "X (Twitter)", "MAX", "Threads", "GitHub", "YouTube")
    private val accounts = mutableListOf("ADMIN")

    private val logReceiver = object : BroadcastReceiver() {
        override fun onReceive(c: Context?, i: Intent?) {
            val msg = i?.getStringExtra("msg") ?: return
            val status = i?.getStringExtra("status") ?: "RUNNING"
            tvStatusBot.text = "Status Bot: $status"
            tvLiveLog.append("\n$msg")
            val prefs = getSharedPreferences("prbot", MODE_PRIVATE)
            val history = prefs.getString("history", "") ?: ""
            prefs.edit().putString("history", "[$status] $msg\n$history").apply()
            refreshActivity()
        }
    }

    private val statsReceiver = object : BroadcastReceiver() {
        override fun onReceive(c: Context?, i: Intent?) {
            val r = i?.getStringExtra("reward") ?: "0,0000"
            tvTodayReward.text = "+$r"
            tvTodayCount.text = "reward dari ${i?.getIntExtra("tasks", 0) ?: 0} aksi"
            tvBalance.text = r
            tvProfilSaldo.text = "$$r"
            tvStatFollow.text = (i?.getIntExtra("follow", 0) ?: 0).toString()
            tvStatLike.text = (i?.getIntExtra("like", 0) ?: 0).toString()
            tvStatComment.text = (i?.getIntExtra("comment", 0) ?: 0).toString()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        webPr = findViewById(R.id.webPr)
        webIg = findViewById(R.id.webIg)
        webLogin = findViewById(R.id.webLogin)
        loginOverlay = findViewById(R.id.loginOverlay)
        pageBeranda = findViewById(R.id.pageBeranda)
        pageDaftar = findViewById(R.id.pageDaftar)
        pageAkun = findViewById(R.id.pageAkun)
        pageAtur = findViewById(R.id.pageAtur)
        pageProfil = findViewById(R.id.pageProfil)
        tvStatusBot = findViewById(R.id.tvStatusBot)
        tvLiveLog = findViewById(R.id.tvLiveLog)
        tvBalance = findViewById(R.id.tvBalance)
        tvTodayReward = findViewById(R.id.tvTodayReward)
        tvTodayCount = findViewById(R.id.tvTodayCount)
        tvStatFollow = findViewById(R.id.tvStatFollow)
        tvStatLike = findViewById(R.id.tvStatLike)
        tvStatComment = findViewById(R.id.tvStatComment)
        tvProfilSaldo = findViewById(R.id.tvProfilSaldo)
        activityContainer = findViewById(R.id.activityContainer)
        taskListContainer = findViewById(R.id.taskListContainer)
        accountListContainer = findViewById(R.id.accountListContainer)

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
        init(webPr); init(webIg); init(webLogin)

        findViewById<Button>(R.id.btnCloseLogin).setOnClickListener {
            loginOverlay.visibility = View.GONE
            webLogin.loadUrl("about:blank")
        }

        val navButtons = listOf(
            findViewById<Button>(R.id.navBeranda) to pageBeranda,
            findViewById<Button>(R.id.navDaftar) to pageDaftar,
            findViewById<Button>(R.id.navAkun) to pageAkun,
            findViewById<Button>(R.id.navAtur) to pageAtur,
            findViewById<Button>(R.id.navProfil) to pageProfil
        )
        fun switchTab(selected: Button, page: View) {
            navButtons.forEach { (b, p) ->
                b.setBackgroundColor(0xFF141A23.toInt())
                b.setTextColor(0xFF8B949E.toInt())
                p.visibility = View.GONE
            }
            selected.setBackgroundColor(0xFF4F7CFF.toInt())
            selected.setTextColor(0xFFFFFFFF.toInt())
            page.visibility = View.VISIBLE
        }
        navButtons.forEach { (btn, page) ->
            btn.setOnClickListener { switchTab(btn, page) }
        }

        val spinnerPlatform = findViewById<Spinner>(R.id.spinnerPlatform)
        spinnerPlatform.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, platforms)
        val spinnerAkunSetting = findViewById<Spinner>(R.id.spinnerAkunSetting)
        spinnerAkunSetting.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, accounts)

        findViewById<Button>(R.id.btnTambahAkun).setOnClickListener {
            val nama = findViewById<EditText>(R.id.etAkunPlatform).text.toString().trim()
            if (nama.isNotEmpty()) {
                accounts.add(nama)
                refreshAccounts()
                Toast.makeText(this, "Akun $nama ditambahkan", Toast.LENGTH_SHORT).show()
            }
        }

        findViewById<Button>(R.id.btnStartQuick).setOnClickListener {
            ContextCompat.startForegroundService(this, Intent(this, BotService::class.java))
            tvStatusBot.text = "Status Bot: RUNNING"
        }
        findViewById<Button>(R.id.btnStartBot).setOnClickListener {
            ContextCompat.startForegroundService(this, Intent(this, BotService::class.java))
            tvStatusBot.text = "Status Bot: RUNNING"
        }
        findViewById<Button>(R.id.btnStopBot).setOnClickListener {
            stopService(Intent(this, BotService::class.java))
            tvStatusBot.text = "Status Bot: STOPPED"
        }
        findViewById<Button>(R.id.btnLoginPR).setOnClickListener {
            loginOverlay.visibility = View.VISIBLE
            webLogin.loadUrl("https://pr.social/dashboard")
        }
        findViewById<Button>(R.id.btnLoginIG).setOnClickListener {
            loginOverlay.visibility = View.VISIBLE
            webLogin.loadUrl("https://www.instagram.com/accounts/login/")
        }

        findViewById<Button>(R.id.btnRefreshTasks).setOnClickListener {
            webPr.loadUrl("https://pr.social/tasks?net=instagram")
            webPr.evaluateJavascript("""
                (function(){
                  const res=[];
                  document.querySelectorAll('div, li, article').forEach(el=>{
                    const t=(el.innerText||'').trim();
                    if(t.length>300) return;
                    if(!/Ikuti|Sukai|Komentar|Follow|Like/i.test(t)) return;
                    res.push(t.slice(0,120));
                  });
                  return JSON.stringify(res.slice(0,20));
                })()
            """.trimIndent()) { raw ->
                try {
                    val arr = JSONArray(raw.replace("\\\"", "\""))
                    taskListContainer.removeAllViews()
                    for (i in 0 until arr.length()) {
                        val tv = TextView(this)
                        tv.text = arr.getString(i)
                        tv.setTextColor(0xFFFFFFFF.toInt())
                        tv.setPadding(16, 16, 16, 16)
                        taskListContainer.addView(tv)
                    }
                } catch (_: Exception) {}
            }
        }

        ContextCompat.registerReceiver(this, logReceiver, IntentFilter("BOT_LOG"), ContextCompat.RECEIVER_NOT_EXPORTED)
        ContextCompat.registerReceiver(this, statsReceiver, IntentFilter("BOT_STATS"), ContextCompat.RECEIVER_NOT_EXPORTED)
        refreshActivity()
        refreshAccounts()
    }

    override fun onBackPressed() {
        if (loginOverlay.visibility == View.VISIBLE) {
            loginOverlay.visibility = View.GONE
            webLogin.loadUrl("about:blank")
        } else {
            super.onBackPressed()
        }
    }

    private fun refreshActivity() {
        val prefs = getSharedPreferences("prbot", MODE_PRIVATE)
        val history = prefs.getString("history", "") ?: ""
        activityContainer.removeAllViews()
        val lines = history.split("\n").filter { it.isNotBlank() }.take(4)
        if (lines.isEmpty()) {
            val tv = TextView(this)
            tv.text = "Belum ada aktivitas."
            tv.setTextColor(0xFF8B949E.toInt())
            tv.setPadding(24, 24, 24, 24)
            activityContainer.addView(tv)
        } else {
            lines.forEach { line ->
                val tv = TextView(this)
                tv.text = line
                tv.setTextColor(0xFFFFFFFF.toInt())
                tv.textSize = 12f
                tv.setPadding(24, 16, 24, 16)
                activityContainer.addView(tv)
            }
        }
    }

    private fun refreshAccounts() {
        accountListContainer.removeAllViews()
        accounts.forEach { acc ->
            val tv = TextView(this)
            tv.text = "• $acc"
            tv.setTextColor(0xFFFFFFFF.toInt())
            tv.setPadding(16, 16, 16, 16)
            accountListContainer.addView(tv)
        }
        val spinnerAkunSetting = findViewById<Spinner>(R.id.spinnerAkunSetting)
        spinnerAkunSetting.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, accounts)
    }
}

class BotService : Service() {
    private lateinit var webPr: WebView
    private lateinit var webIg: WebView
    private val handler = Handler(Looper.getMainLooper())
    private var running = false
    private var taskCount = 0
    private var emptyCount = 0
    private var totalReward = 0.0
    private var followCount = 0
    private var likeCount = 0
    private var commentCount = 0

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
                for (i in 0 until arr.length()) candidates.add(arr.getJSONObject(i))
                if (candidates.isEmpty()) {
                    emptyCount++
                    log("Tugas kosong (#$emptyCount)", "WAITING")
                    handler.postDelayed({ scan() }, 15000L)
                    return@eval
                }
                emptyCount = 0
                val task = candidates.maxByOrNull { it.getDouble("reward") }!!
                clickTask(task)
            } catch (e: Exception) {
                log("Scan err: ${e.message}", "ERROR")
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
                state == "EXHAUSTED" -> { log("Tugas habis", "COOLDOWN"); closeAndNext() }
                state.startsWith("COOLDOWN") -> {
                    log("Cooldown: $state", "COOLDOWN")
                    handler.postDelayed({ waitModal(retry) }, 1000)
                }
                state == "READY" -> {
                    eval(webPr, JS_CLICK_START) { r ->
                        if (r == "CLICKED") {
                            taskCount++
                            log("Klik Mulai #$taskCount", "RUNNING")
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
                log("Buka $url", "RUNNING")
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
                log("Sesi IG expired, berhenti", "ERROR")
                stopSelf()
                return@eval
            }
            eval(webIg, JS_IG_FOLLOW) { r ->
                if (r == "CLICKED") {
                    log("Follow OK", "RUNNING")
                    totalReward += 0.0019
                    followCount++
                    sendStats()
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
                log("Sedang ditinjau ✅", "COOLDOWN")
                closeAndNext()
            } else {
                eval(webPr, JS_CLICK_PERIKSA) { _ ->
                    handler.postDelayed({ clickPeriksa(retry + 1) }, 2000)
                }
            }
        }
    }

    private fun closeAndNext() {
        eval(webPr, JS_CLOSE) { _ -> }
        val wait = Random.nextInt(20, 31) * 1000L
        log("Jeda ${wait / 1000} detik", "COOLDOWN")
        handler.postDelayed({ scan() }, wait)
    }

    private fun eval(w: WebView, js: String, cb: ((String) -> Unit)?) {
        w.evaluateJavascript(js) { raw ->
            val clean = raw?.trim()?.trim('"') ?: ""
            cb?.invoke(clean)
        }
    }

    private fun sendStats() {
        sendBroadcast(Intent("BOT_STATS")
            .putExtra("reward", String.format("%.4f", totalReward).replace('.', ','))
            .putExtra("tasks", taskCount)
            .putExtra("follow", followCount)
            .putExtra("like", likeCount)
            .putExtra("comment", commentCount))
    }

    private fun log(msg: String, status: String) {
        val t = java.text.SimpleDateFormat("HH:mm:ss", java.util.Locale.getDefault()).format(java.util.Date())
        sendBroadcast(Intent("BOT_LOG").putExtra("msg", "[$t] $msg").putExtra("status", status))
        startForeground(1, buildNotification(msg))
    }

    private fun buildNotification(text: String): Notification {
        val ch = "bot"
        val nm = getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= 26) {
            nm.createNotificationChannel(NotificationChannel(ch, "Bot", NotificationManager.IMPORTANCE_LOW))
        }
        return NotificationCompat.Builder(this, ch)
            .setContentTitle("PR Bot Studio")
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