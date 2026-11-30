package com.antos.netswitch

import android.view.accessibility.AccessibilityNodeInfo as Node

internal val systemPackages = setOf("com.android.phone", "com.android.settings")
internal class Scan { var backwards = true; var previous: List<String>? = null }

/** A new snapshot for each poll. Read text only in identified controls or option rows. */
internal class Screen(private val root: Node?, private val activity: String, private val scan: Scan) : SwitchRun.Screen {
    private val pkg = root?.packageName?.toString()
    private fun nodes(start: Node?): Sequence<Node> = sequence {
        val queue = ArrayDeque<Node>()
        if (start != null) queue.add(start)
        var count = 0
        while (queue.isNotEmpty() && count++ < 450) {
            val n = queue.removeFirst()
            yield(n)
            for (i in 0 until n.childCount) n.getChild(i)?.let(queue::addLast)
        }
    }
    private fun id(name: String) = root?.findAccessibilityNodeInfosByViewId("$pkg:id/$name")?.singleOrNull()
    private fun exact(start: Node?, value: String) =
        start?.findAccessibilityNodeInfosByText(value)?.filter { it.isVisibleToUser && it.text?.toString()?.trim() == value }?.singleOrNull()
    private fun spinner(name: String, label: String): Node? {
        id(name)?.let { return it }
        val anchor = exact(root, label) ?: exact(root, "$label:") ?: return null
        val parent = anchor.parent ?: return null
        val children = (0 until parent.childCount).mapNotNull(parent::getChild)
        val index = children.indexOf(anchor)
        return if (index >= 0) children.getOrNull(index + 1)?.takeIf { it.className == "android.widget.Spinner" } else null
    }
    private fun phoneControl() = spinner("phoneIndex", "Select Phone Index")
    private fun networkControl() = spinner("preferredNetworkType", "Set preferred network type")
    private fun value(control: Node?) = nodes(control).mapNotNull { it.text?.toString()?.trim() }
        .filter { it.isNotEmpty() }.distinct().singleOrNull()
    private fun press(node: Node?, boundary: Node?): Boolean {
        var n = node
        while (n != null && n != boundary) {
            if (n.isEnabled && n.isVisibleToUser && n.isClickable) return n.performAction(Node.ACTION_CLICK)
            n = n.parent
        }
        return false
    }
    override fun testing() = pkg == "com.android.settings" &&
        (activity.endsWith("TestingSettingsActivity") || exact(root, "Testing") != null)
    override fun enterRadio() = press(exact(root, "Phone information"), root)
    override fun radio() = pkg in systemPackages && (id("phoneIndex") != null || id("preferredNetworkType") != null ||
        (activity.endsWith(".RadioInfo") && (phoneControl() != null || networkControl() != null)))
    override fun phone() = value(phoneControl())
    override fun mode() = value(networkControl())?.takeIf {
        it.length <= 96 && Regex("(?i)(NR|LTE|GSM|WCDMA|CDMA|EvDo|TD.SCDMA|Global).*").matches(it)
    }
    override fun openPhone() = open(phoneControl())
    override fun openMode() = open(networkControl())
    private fun open(control: Node?): Boolean {
        scan.backwards = true
        scan.previous = null
        return control?.let { it.isEnabled && it.isVisibleToUser && it.performAction(Node.ACTION_CLICK) } == true
    }
    private fun listNode() = nodes(root).firstOrNull { it.isVisibleToUser && it.className == "android.widget.ListView" }
    override fun list() = pkg in systemPackages && listNode() != null && id("preferredNetworkType") == null && id("phoneIndex") == null
    override fun pick(exactValue: String): Boolean {
        val list = listNode() ?: return false
        return press(exact(list, exactValue), list)
    }
    override fun scanList(): Boolean {
        val list = listNode() ?: return false
        val visible = nodes(list).filter { it.isVisibleToUser }.mapNotNull { it.text?.toString() }.toList()
        val changed = scan.previous != visible
        scan.previous = visible
        if (scan.backwards && changed && list.performAction(Node.ACTION_SCROLL_BACKWARD)) return true
        if (scan.backwards) { scan.backwards = false; scan.previous = null }
        else if (!changed) return false
        return list.performAction(Node.ACTION_SCROLL_FORWARD)
    }
    override fun reveal(phone: Boolean) {
        val control = if (phone) phoneControl() else networkControl()
        if (control?.performAction(Node.AccessibilityAction.ACTION_SHOW_ON_SCREEN.id) == true) return
        nodes(root).firstOrNull { it.isScrollable && it.className?.toString()?.endsWith("ScrollView") == true }
            ?.performAction(if (phone) Node.ACTION_SCROLL_BACKWARD else Node.ACTION_SCROLL_FORWARD)
    }
}
