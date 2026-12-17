package online.aiwolfie.hatcut

import android.content.Context

class EditorPreferences(context: Context) {
    private val prefs = context.getSharedPreferences("editor", Context.MODE_PRIVATE)
    var interrupted: String?
        get() = prefs.getString("open_project", null)
        set(value) { prefs.edit().putString("open_project", value).apply() }
    var resolution: Int
        get() = prefs.getInt("resolution", 0)
        set(value) { prefs.edit().putInt("resolution", value).apply() }
    var fps: Int
        get() = prefs.getInt("fps", 30)
        set(value) { prefs.edit().putInt("fps", value).apply() }
    var keepAwake: Boolean
        get() = prefs.getBoolean("awake", true)
        set(value) { prefs.edit().putBoolean("awake", value).apply() }
}
