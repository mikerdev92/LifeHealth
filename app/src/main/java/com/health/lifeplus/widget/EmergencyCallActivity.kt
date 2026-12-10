package com.health.lifeplus.widget

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import com.health.lifeplus.R

/**
 * Opens the phone dialer for one saved number, or a chooser when several are saved.
 * Uses ACTION_DIAL so the app never places the call itself.
 */
class EmergencyCallActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val numbers = intent.getStringArrayListExtra(EXTRA_NUMBERS).orEmpty()
            .map(::normalizeEmergencyNumber)
            .filter { it.count(Char::isDigit) >= 3 }
            .distinct()
        when {
            numbers.isEmpty() -> {
                Toast.makeText(this, R.string.widget_emergency_empty, Toast.LENGTH_SHORT).show()
                finish()
            }
            numbers.size == 1 -> {
                dial(numbers[0])
                finish()
            }
            else -> {
                AlertDialog.Builder(this)
                    .setTitle(R.string.widget_emergency_pick)
                    .setItems(numbers.toTypedArray()) { _, which ->
                        dial(numbers[which])
                        finish()
                    }
                    .setNegativeButton(android.R.string.cancel) { _, _ -> finish() }
                    .setOnCancelListener { finish() }
                    .show()
            }
        }
    }

    private fun dial(number: String) {
        startActivity(Intent(Intent.ACTION_DIAL, Uri.fromParts("tel", number, null)))
    }

    companion object {
        const val EXTRA_NUMBERS = "emergency_numbers"
    }
}
