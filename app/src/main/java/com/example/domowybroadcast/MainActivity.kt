package com.example.domowybroadcast
import android.accessibilityservice.AccessibilityService
import android.annotation.SuppressLint
import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.IBinder
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
object BroadcastState {
var shouldAutoSend = false
var pendingCommand = ""
}
class MainActivity : AppCompatActivity() {
override fun onCreate(savedInstanceState: Bundle?) {
super.onCreate(savedInstanceState)
if (Settings.canDrawOverlays(this)) {
startOverlayAndMinimize()
} else {
showPermissionsSetupScreen()
}
}
override fun onResume() {
super.onResume()
if (Settings.canDrawOverlays(this)) {
startOverlayAndMinimize()
}
}
private fun startOverlayAndMinimize() {
startService(Intent(this, FloatingBroadcastService::class.java))
finish()
}
private fun showPermissionsSetupScreen() {
val layout = LinearLayout(this).apply {
orientation = LinearLayout.VERTICAL
setPadding(48, 64, 48, 48)
gravity = Gravity.CENTER_VERTICAL
}
val title = TextView(this).apply {
text = "Konfiguracja wymagana (raz)"
textSize = 20f
setTextColor(Color.parseColor("#1E3A8A"))
setPadding(0, 0, 0, 24)
}
val desc = TextView(this).apply {
text = "Przyznaj uprawnienia do pływającego okienka oraz usługi ułatwień dostępu:"
textSize = 14f
setPadding(0, 0, 0, 32)
}
val overlayBtn = Button(this).apply {
text = "1. Zezwól na okienko (Overlay)"
setBackgroundColor(Color.parseColor("#2563EB"))
setTextColor(Color.WHITE)
}
val accessibilityBtn = Button(this).apply {
text = "2. Włącz auto-wysyłanie (Ułatwienia)"
}
overlayBtn.setOnClickListener {
startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
}
accessibilityBtn.setOnClickListener {
startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
}
layout.addView(title)
layout.addView(desc)
layout.addView(overlayBtn)
layout.addView(accessibilityBtn)
setContentView(layout)
}
}
fun buildBroadcastCommand(text: String, speakers: List<String>): String = when {
speakers.isEmpty() || speakers.size == 3 -> "Nadaj komunikat: $text"
speakers.size == 1 -> "Nadaj komunikat na ${speakers[0]}:$text"
else -> "Nadaj komunikat na ${speakers.joinToString(" i ")}: $text"
}
fun triggerAssistantBroadcast(context: Context, command: String) {
BroadcastState.pendingCommand = command
BroadcastState.shouldAutoSend = true
try {
val intent = Intent(Intent.ACTION_SEARCH).apply {
setPackage("com.google.android.googlequicksearchbox")
putExtra("query", command)
flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
}
context.startActivity(intent)
} catch (e: Exception) {
Toast.makeText(context, "Brak aplikacji Google / Asystenta", Toast.LENGTH_SHORT).show()
}
}
class FloatingBroadcastService : Service() {
private lateinit var windowManager: WindowManager
private lateinit var floatingView: LinearLayout
private var isViewAdded = false
override fun onBind(intent: Intent?): IBinder? = null
@SuppressLint("ClickableViewAccessibility")
override fun onCreate() {
super.onCreate()
windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
val layoutType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
} else {
@Suppress("DEPRECATION")
WindowManager.LayoutParams.TYPE_PHONE
}
val params = WindowManager.LayoutParams(
WindowManager.LayoutParams.WRAP_CONTENT,
WindowManager.LayoutParams.WRAP_CONTENT,
layoutType,
WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
PixelFormat.TRANSLUCENT
).apply {
gravity = Gravity.TOP or Gravity.START
x = 80
y = 220
}
floatingView = LinearLayout(this).apply {
orientation = LinearLayout.VERTICAL
setBackgroundColor(Color.parseColor("#F5FFFFFF"))
setPadding(28, 24, 28, 24)
elevation = 16f
}
val header = TextView(this).apply {
text = "Broadcast (przeciągnij)"
textSize = 14f
setTextColor(Color.parseColor("#1E3A8A"))
setPadding(0, 0, 0, 12)
}
val input = EditText(this).apply {
hint = "Treść komunikatu..."
minWidth = 560
}
val cbHub = CheckBox(this).apply { text = "Nest Hub"; isChecked = true }
val cbMini = CheckBox(this).apply { text = "Głośnik Mini" }
val cbMaxi = CheckBox(this).apply { text = "Głośnik Maxi" }
val btnRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
val sendBtn = Button(this).apply {
text = "Wyślij"
setBackgroundColor(Color.parseColor("#2563EB"))
setTextColor(Color.WHITE)
}
val closeBtn = Button(this).apply { text = "Zamknij" }
btnRow.addView(sendBtn)
btnRow.addView(closeBtn)
floatingView.addView(header)
floatingView.addView(input)
floatingView.addView(cbHub)
floatingView.addView(cbMini)
floatingView.addView(cbMaxi)
floatingView.addView(btnRow)
var initialX = 0
var initialY = 0
var initialTouchX = 0f
var initialTouchY = 0f
header.setOnTouchListener { _, event ->
when (event.action) {
MotionEvent.ACTION_DOWN -> {
initialX = params.x
initialY = params.y
initialTouchX = event.rawX
initialTouchY = event.rawY
true
}
MotionEvent.ACTION_MOVE -> {
params.x = initialX + (event.rawX - initialTouchX).toInt()
params.y = initialY + (event.rawY - initialTouchY).toInt()
windowManager.updateViewLayout(floatingView, params)
true
}
else -> false
}
}
sendBtn.setOnClickListener {
val text = input.text.toString().trim()
if (text.isEmpty()) {
Toast.makeText(this, "Wpisz treść", Toast.LENGTH_SHORT).show()
return@setOnClickListener
}
val speakers = mutableListOf<String>()
if (cbHub.isChecked) speakers.add("Nest Hub")
if (cbMini.isChecked) speakers.add("Głośnik Mini")
if (cbMaxi.isChecked) speakers.add("Głośnik Maxi")
triggerAssistantBroadcast(this, buildBroadcastCommand(text, speakers))
input.setText("")
}
closeBtn.setOnClickListener { stopSelf() }
windowManager.addView(floatingView, params)
isViewAdded = true
}
override fun onDestroy() {
super.onDestroy()
if (isViewAdded) {
try {
windowManager.removeView(floatingView)
} catch (_: Exception) {}
isViewAdded = false
}
}
}
class BroadcastAccessibilityService : AccessibilityService() {
override fun onAccessibilityEvent(event: AccessibilityEvent?) {
if (!BroadcastState.shouldAutoSend) return
val rootNode = rootInActiveWindow ?: return
val sendButtons = ArrayList<AccessibilityNodeInfo>()
rootNode.findAccessibilityNodeInfosByText("Wyślij")?.let { sendButtons.addAll(it) }
rootNode.findAccessibilityNodeInfosByText("Send")?.let { sendButtons.addAll(it) }
rootNode.findAccessibilityNodeInfosByText("Szukaj")?.let { sendButtons.addAll(it) }
for (node in sendButtons) {
if (node.isClickable) {
node.performAction(AccessibilityNodeInfo.ACTION_CLICK)
BroadcastState.shouldAutoSend = false
return
}
}
}
override fun onInterrupt() {}
}
