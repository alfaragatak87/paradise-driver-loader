// Application: memegang satu Engine untuk seluruh proses, supaya state, log, dan skrip yang jalan tidak hilang saat layar ditutup.
package id.alfa.paradise

import android.app.Application
import id.alfa.paradise.ui.Engine

class ParadiseApp : Application() {
    val engine: Engine by lazy { Engine(this) }
}
