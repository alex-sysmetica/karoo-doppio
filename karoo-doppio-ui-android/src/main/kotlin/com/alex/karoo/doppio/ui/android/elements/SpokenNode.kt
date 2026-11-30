package com.alex.karoo.doppio.ui.android.elements

import android.view.View
import androidx.core.view.AccessibilityDelegateCompat
import androidx.core.view.ViewCompat
import androidx.core.view.accessibility.AccessibilityNodeInfoCompat
import com.alex.karoo.doppio.ui.Spoken
import com.alex.karoo.doppio.ui.SpokenRole

// The one place that puts a Spoken on a view. Every element view calls speakOrHide in bind; the
// host calls speak for a stop after each bind, so the stop's text wins.

/**
 * Makes this view speak [spoken]: its label, its state with the position, its role. The view
 * becomes important for accessibility.
 *
 * The role is the class name of the view's accessibility node, set by the view's accessibility
 * delegate. Add an action with `ViewCompat.replaceAccessibilityAction`, which keeps it: another
 * delegate would drop the role.
 */
fun View.speak(spoken: Spoken) {
    importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_YES
    contentDescription = spoken.label
    ViewCompat.setStateDescription(this, spoken.stateText())
    ViewCompat.setAccessibilityHeading(this, spoken.role == SpokenRole.HEADING)
    ViewCompat.setAccessibilityDelegate(this, RoleDelegates.of(spoken.role))
}

/**
 * [speak], or nothing to say: without [spoken] the view is not important for accessibility.
 *
 * A view the screen reader is on stays as it is: it is a stop, and the host speaks for it right
 * after the bind. Hiding it in between would take the reader off the control that was pressed.
 */
fun View.speakOrHide(spoken: Spoken?) {
    if (spoken != null) return speak(spoken)
    if (isAccessibilityFocused) return
    importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
    contentDescription = null
    ViewCompat.setStateDescription(this, null)
    ViewCompat.setAccessibilityHeading(this, false)
}

/** What a screen reader says as the state: the state, then the position, either may be absent. */
fun Spoken.stateText(): String? =
    listOfNotNull(state, position).filter { it.isNotEmpty() }.joinToString(", ").ifEmpty { null }

/** The class name of the node of this role; `null`: a heading, which is a flag and no class. */
val SpokenRole.nodeClass: String?
    get() = when (this) {
        SpokenRole.BUTTON -> "android.widget.Button"
        SpokenRole.SWITCH -> "android.widget.Switch"
        SpokenRole.OPTION -> "android.widget.RadioButton"
        SpokenRole.IMAGE -> "android.widget.ImageView"
        SpokenRole.TEXT -> "android.widget.TextView"
        SpokenRole.HEADING -> null
    }

/** One delegate per role, shared by every view: it holds no state of a view. */
private object RoleDelegates {
    private val all = SpokenRole.entries.associateWith { RoleDelegate(it.nodeClass) }

    fun of(role: SpokenRole): AccessibilityDelegateCompat = all.getValue(role)
}

private class RoleDelegate(private val nodeClass: String?) : AccessibilityDelegateCompat() {
    override fun onInitializeAccessibilityNodeInfo(
        host: View,
        info: AccessibilityNodeInfoCompat,
    ) {
        super.onInitializeAccessibilityNodeInfo(host, info)
        if (nodeClass != null) info.className = nodeClass
    }
}
