package es.dagarin.mementos.ui

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import androidx.annotation.DrawableRes
import es.dagarin.mementos.R

data class IconOption(val alias: String, val label: String, @DrawableRes val preview: Int)

/** Los cinco iconos de la app. El primero (2) es el de serie. */
object AppIcons {
    val options = listOf(
        IconOption("IconDefault", "Ámbar", R.drawable.ic_preview_2),
        IconOption("Icon1", "Verde", R.drawable.ic_preview_1),
        IconOption("Icon2A", "Oscuro", R.drawable.ic_preview_2a),
        IconOption("Icon2B", "Ciruela", R.drawable.ic_preview_2b),
        IconOption("Icon2C", "Índigo", R.drawable.ic_preview_2c),
    )

    private fun component(ctx: Context, alias: String) = ComponentName(ctx.packageName, "es.dagarin.mementos.$alias")

    fun current(ctx: Context): String {
        val pm = ctx.packageManager
        return options.firstOrNull {
            val s = pm.getComponentEnabledSetting(component(ctx, it.alias))
            s == PackageManager.COMPONENT_ENABLED_STATE_ENABLED ||
                (s == PackageManager.COMPONENT_ENABLED_STATE_DEFAULT && it.alias == "IconDefault")
        }?.alias ?: "IconDefault"
    }

    fun set(ctx: Context, alias: String) {
        val pm = ctx.packageManager
        // Primero se activa el nuevo y luego se desactivan los demás, para no quedarse sin icono
        pm.setComponentEnabledSetting(
            component(ctx, alias), PackageManager.COMPONENT_ENABLED_STATE_ENABLED, PackageManager.DONT_KILL_APP,
        )
        // El color de acento de la app sigue al icono
        (ctx.applicationContext as es.dagarin.mementos.MementosApp).ajustes.setIcono(alias)
        for (o in options) if (o.alias != alias) {
            pm.setComponentEnabledSetting(
                component(ctx, o.alias), PackageManager.COMPONENT_ENABLED_STATE_DISABLED, PackageManager.DONT_KILL_APP,
            )
        }
    }
}
