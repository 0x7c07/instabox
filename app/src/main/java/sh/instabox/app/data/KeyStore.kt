package sh.instabox.app.data

import android.content.Context

class KeyStore(context: Context) {
    private val prefs = context.getSharedPreferences("instabox", Context.MODE_PRIVATE)

    var apiKey: String?
        get() = prefs.getString("api_key", null)
        set(value) {
            val editor = prefs.edit()
            if (value.isNullOrBlank()) {
                editor.remove("api_key")
            } else {
                editor.putString("api_key", value)
            }
            editor.apply()
        }
}
