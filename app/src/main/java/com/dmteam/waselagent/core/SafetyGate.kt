package com.dmteam.waselagent.core

object SafetyGate {
    private val blockedPackages = setOf(
        "com.google.android.apps.walletnfcrel",
        "com.paypal.android.p2pmobile",
        "com.fawry.myfawry",
        "com.vodafone.ana",
        "com.instapay.app",
        "com.eg.android.AlipayGphone"
    )

    private val sensitiveActionKeywords = listOf(
        "pay", "checkout", "purchase", "buy now", "confirm order", "delete",
        "remove account", "send money", "transfer", "place order", "uninstall",
        "دفع", "شراء", "تأكيد الطلب", "احذف", "حذف", "تحويل", "مسح الحساب", "إتمام الطلب", "إلغاء تثبيت"
    )

    fun isBlockedPackage(packageName: String?): Boolean {
        if (packageName.isNullOrBlank()) return false
        val lower = packageName.lowercase()
        return blockedPackages.contains(lower) || lower.contains("bank") || lower.contains("wallet")
    }

    fun requiresConfirmation(targetText: String): Boolean {
        val lower = targetText.lowercase()
        return sensitiveActionKeywords.any { lower.contains(it) }
    }
}
