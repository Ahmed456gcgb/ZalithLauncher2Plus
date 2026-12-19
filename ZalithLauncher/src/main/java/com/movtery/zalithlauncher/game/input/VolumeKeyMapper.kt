package com.movtery.zalithlauncher.game.input

import android.content.Context
import android.view.KeyEvent
import org.lwjgl.glfw.CallbackBridge

/**
 * يحوّل أزرار الصوت الى ازرار ماوس / مفاتيح داخل اللعبة مباشرة (بدون اي وسيط).
 * يُستدعى من VMActivity.dispatchKeyEvent، ويرجع true لمنع تغيير الصوت.
 *
 * الاعدادات في SharedPreferences باسم "volume_keys":
 *   enabled (Boolean)  - تشغيل/ايقاف
 *   down_action / up_action (Int) - 0 لا شيء, 1 ضغط يسار (ضرب), 2 ضغط يمين (استخدام), 3 ضغط وسط, 4 مفتاح
 *   down_key / up_key (Int)       - كود GLFW للمفتاح عند الاختيار 4
 */
object VolumeKeyMapper {
    const val ACTION_NONE = 0
    const val ACTION_LEFT = 1
    const val ACTION_RIGHT = 2
    const val ACTION_MIDDLE = 3
    const val ACTION_KEY = 4

    private const val PREFS = "volume_keys"

    private class Slot(var action: Int, var key: Int) {
        @Volatile var pressed = false
    }

    @Volatile private var enabled = true
    private val down = Slot(ACTION_LEFT, 0)   // خفض الصوت = ضرب
    private val up = Slot(ACTION_RIGHT, 0)    // رفع الصوت = استخدام/وضع

    /** تحميل الاعدادات (يُستدعى في onResume) */
    fun load(context: Context) {
        val sp = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        enabled = sp.getBoolean("enabled", true)
        down.action = sp.getInt("down_action", ACTION_LEFT)
        down.key = sp.getInt("down_key", 0)
        up.action = sp.getInt("up_action", ACTION_RIGHT)
        up.key = sp.getInt("up_key", 0)
    }

    fun save(context: Context, enabled: Boolean, downAction: Int, downKey: Int, upAction: Int, upKey: Int) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putBoolean("enabled", enabled)
            .putInt("down_action", downAction).putInt("down_key", downKey)
            .putInt("up_action", upAction).putInt("up_key", upKey)
            .apply()
        load(context)
    }

    /** @return true اذا تم التعامل مع الحدث (فيُمنع تغيير الصوت) */
    fun handle(event: KeyEvent): Boolean {
        if (!enabled) return false
        val slot = when (event.keyCode) {
            KeyEvent.KEYCODE_VOLUME_DOWN -> down
            KeyEvent.KEYCODE_VOLUME_UP -> up
            else -> return false
        }
        if (slot.action == ACTION_NONE) return false
        when (event.action) {
            KeyEvent.ACTION_DOWN -> if (event.repeatCount == 0) send(slot, true)
            KeyEvent.ACTION_UP -> send(slot, false)
        }
        return true
    }

    /** يحرر اي ازرار عالقة (عند ايقاف الActivity مثلا) */
    fun releaseAll() {
        send(down, false)
        send(up, false)
    }

    private fun send(slot: Slot, pressed: Boolean) {
        if (slot.pressed == pressed) return
        slot.pressed = pressed
        when (slot.action) {
            ACTION_LEFT -> CallbackBridge.sendMouseButton(0, pressed)    // GLFW_MOUSE_BUTTON_LEFT
            ACTION_RIGHT -> CallbackBridge.sendMouseButton(1, pressed)   // GLFW_MOUSE_BUTTON_RIGHT
            ACTION_MIDDLE -> CallbackBridge.sendMouseButton(2, pressed)  // GLFW_MOUSE_BUTTON_MIDDLE
            ACTION_KEY -> if (slot.key != 0) {
                CallbackBridge.sendKeyPress(slot.key, CallbackBridge.getCurrentMods(), pressed)
            }
        }
    }
}
