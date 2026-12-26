package com.aitrainer.game

import com.badlogic.gdx.Preferences

class GdxProgressBag(private val prefs: Preferences) : ProgressBag {
    override fun getInt(key: String, default: Int) = prefs.getInteger(key, default)
    override fun getLong(key: String, default: Long) = prefs.getLong(key, default)
    override fun getString(key: String, default: String) = prefs.getString(key, default)
    override fun putInt(key: String, value: Int) { prefs.putInteger(key, value) }
    override fun putLong(key: String, value: Long) { prefs.putLong(key, value) }
    override fun putString(key: String, value: String) { prefs.putString(key, value) }
    override fun flush() { prefs.flush() }
}
