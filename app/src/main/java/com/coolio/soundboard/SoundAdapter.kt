package com.coolio.soundboard

import android.graphics.Typeface
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.ViewOutlineProvider
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import java.io.File

class SoundAdapter(
    private val ui: Ui,
    private val imagesDir: () -> File,
    private val onPlay: (Sound) -> Unit,
    private val onMenu: (Sound) -> Unit
) : RecyclerView.Adapter<SoundAdapter.VH>() {

    private var items: List<Sound> = emptyList()

    init {
        setHasStableIds(true)
    }

    class VH(
        val card: FrameLayout,
        val image: ImageView,
        val placeholder: TextView,
        val name: TextView,
        val menu: TextView
    ) : RecyclerView.ViewHolder(card)

    fun submit(list: List<Sound>) {
        items = list
        notifyDataSetChanged()
    }

    override fun getItemCount() = items.size

    override fun getItemId(position: Int): Long = items[position].id

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val m = ui.dp(6)
        val card = FrameLayout(ui.ctx).apply {
            layoutParams = RecyclerView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ui.dp(200)
            ).apply { setMargins(m, m, m, m) }
            background = ui.stateBg(ui.pal.card, ui.pal.cardHover, ui.dp(20))
            clipToOutline = true
            outlineProvider = ViewOutlineProvider.BACKGROUND
            isClickable = true
            isFocusable = true
        }
        val image = ImageView(ui.ctx).apply { scaleType = ImageView.ScaleType.CENTER_CROP }
        card.addView(image, FrameLayout.LayoutParams(-1, -1))

        val placeholder = TextView(ui.ctx).apply {
            text = "\u266A"
            textSize = 56f
            gravity = Gravity.CENTER
            setTextColor(0xFF3A3A3A.toInt())
        }
        card.addView(placeholder, FrameLayout.LayoutParams(-1, -1))

        val name = TextView(ui.ctx).apply {
            textSize = 18f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(ui.pal.text)
            maxLines = 2
            ellipsize = TextUtils.TruncateAt.END
            setBackgroundColor(0xB3000000.toInt())
            setPadding(ui.dp(14), ui.dp(10), ui.dp(14), ui.dp(10))
        }
        card.addView(name, FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM))

        val menu = TextView(ui.ctx).apply {
            text = "\u22EE"
            textSize = 26f
            gravity = Gravity.CENTER
            setTextColor(ui.pal.text)
            isClickable = true
            isFocusable = true
            background = ui.stateBg(0xB3000000.toInt(), 0xE6444444.toInt(), ui.dp(26))
        }
        card.addView(
            menu,
            FrameLayout.LayoutParams(ui.dp(52), ui.dp(52), Gravity.TOP or Gravity.END).apply {
                setMargins(0, ui.dp(8), ui.dp(8), 0)
            }
        )

        val holder = VH(card, image, placeholder, name, menu)
        card.setOnClickListener {
            val pos = holder.bindingAdapterPosition
            if (pos != RecyclerView.NO_POSITION) {
                card.animate().scaleX(0.96f).scaleY(0.96f).setDuration(70).withEndAction {
                    card.animate().scaleX(1f).scaleY(1f).setDuration(110).start()
                }.start()
                onPlay(items[pos])
            }
        }
        card.setOnLongClickListener {
            val pos = holder.bindingAdapterPosition
            if (pos != RecyclerView.NO_POSITION) onMenu(items[pos])
            true
        }
        menu.setOnClickListener {
            val pos = holder.bindingAdapterPosition
            if (pos != RecyclerView.NO_POSITION) onMenu(items[pos])
        }
        return holder
    }

    override fun onBindViewHolder(h: VH, position: Int) {
        val s = items[position]
        h.name.text = s.name
        val img = s.imageFile
        if (img == null) {
            h.image.tag = null
            h.image.setImageDrawable(null)
            h.placeholder.visibility = View.VISIBLE
        } else {
            val path = File(imagesDir(), img).absolutePath
            h.image.tag = path
            h.image.setImageDrawable(null)
            h.placeholder.visibility = View.VISIBLE
            ImageLoader.load(path, 360) { bmp ->
                if (h.image.tag == path && bmp != null) {
                    h.image.setImageBitmap(bmp)
                    h.placeholder.visibility = View.GONE
                }
            }
        }
    }
}
