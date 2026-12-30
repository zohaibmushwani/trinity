package com.trinity.sample.data.repository

import android.graphics.Paint
import androidx.annotation.StringRes
import com.trinity.sample.R

/** Emoji by kind. Their pictures come from the phone, so each phone shows the ones it has. */
object StickerCatalog {
    class Kind(val id: String, @StringRes val label: Int, private val glyphs: String) {
        /** Without the ones that this phone cannot draw, which would be empty boxes. */
        val shown: List<String> by lazy {
            val paint = Paint()
            glyphs.split(' ').filter { paint.hasGlyph(it) }
        }
    }

    val emoji = listOf(
        Kind("faces", R.string.stickers_faces, "😂 🤣 😍 🥰 😘 😎 🤩 🥳 😜 🤪 😇 🤗 🤔 🤫 🙄 😏 😴 🤯 😱 😭 🥺 😡 🤢 🥶 🥵 😈 👻 💀 🤖 🤡"),
        Kind("hearts", R.string.stickers_hearts, "❤️ 🧡 💛 💚 💙 💜 🖤 🤍 🤎 💔 💕 💞 💓 💗 💖 💘 💝 💋 💌 🌹"),
        Kind("hands", R.string.stickers_hands, "👍 👎 👏 🙌 🙏 🤝 👋 👌 ✌️ 🤞 🤟 🤘 👊 💪 👉 👈 👆 👇 ☝️ ✍️"),
        Kind("party", R.string.stickers_party, "🎉 🎊 🎈 🎁 🎂 🥂 🎆 🎇 ✨ 🔥 💥 🎵 🎶 🎤 🎧 🎸 🥁 🎬 📸 🏆 🥇 🎮"),
        Kind("food", R.string.stickers_food, "☕ 🍵 🧋 🍕 🍔 🍟 🌮 🍜 🍛 🍗 🥗 🍩 🍪 🍰 🍫 🍦 🍓 🍉 🥭 🍋 🌶️ 🥤"),
        Kind("nature", R.string.stickers_nature, "☀️ 🌙 ⭐ 🌟 🌈 ☁️ ⛈️ ❄️ 🌊 🌸 🌻 🌷 🌴 🍀 🍂 🐱 🐶 🦁 🐼 🦋 🐦 🐢"),
        Kind("travel", R.string.stickers_travel, "✈️ 🚗 🏍️ 🚲 🚆 🚢 🚀 🗺️ 📍 🧳 🏖️ 🏔️ 🏕️ 🕌 🗼 🗽 🌍 🌆 🌅 🏠 ⛽ 🎒"),
        Kind("signs", R.string.stickers_signs, "💯 ✅ ❌ ❗ ❓ ⚠️ 🚫 🆕 🆒 🆗 🔴 🟢 🔔 💡 💰 🛒 ⏰ 📌 🔗 ▶️ ⚡ 💬")
    )
}
