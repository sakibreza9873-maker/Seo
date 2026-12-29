package com.example.core

import android.annotation.SuppressLint
import android.content.Context
import android.os.Build
import android.provider.Settings
import java.security.MessageDigest
import java.security.SecureRandom
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

object DeviceUtils {

    private val secureRandom = SecureRandom()
    private const val CODE_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"

    @SuppressLint("HardwareIds")
    fun getConsistentDeviceId(context: Context): String {
        val raw = Settings.Secure.getString(context.contentResolver, Settings.Secure.ANDROID_ID)
            ?.takeIf { it.isNotBlank() }
            ?: "${Build.BRAND}_${Build.MODEL}_${Build.DEVICE}"
        val digest = MessageDigest.getInstance("SHA-256").digest(raw.toByteArray())
        val hex = digest.joinToString("") { "%02x".format(it) }.take(32)
        return "dev_$hex"
    }

    fun getDeviceDisplayName(): String {
        val manufacturer = Build.MANUFACTURER.orEmpty().trim()
        val model = Build.MODEL.orEmpty().trim()
        val combined = if (model.lowercase(Locale.US).startsWith(manufacturer.lowercase(Locale.US))) {
            model
        } else {
            "$manufacturer $model"
        }.trim()
        return combined.ifBlank { "Android Device" }.take(100)
    }

    fun maskEmail(email: String): String {
        val trimmed = email.trim()
        val parts = trimmed.split("@")
        if (parts.size != 2) return "***@***"
        val name = parts[0]
        val domain = parts[1]
        val visible = when {
            name.length <= 2 -> name.take(1)
            else -> name.take(2)
        }
        return "$visible***@$domain"
    }

    /**
     * Masks ~3 middle characters of the email local-part for Multi-Max owner views
     * (e.g. "user@gmail.com" -> "us***r@gmail.com", "creator@gmail.com" -> "cr***or@gmail.com").
     */
    fun maskEmailMiddle3(email: String): String {
        val trimmed = email.trim()
        val atIdx = trimmed.indexOf('@')
        if (atIdx <= 0 || atIdx >= trimmed.lastIndex) return "***@***"
        val local = trimmed.substring(0, atIdx)
        val domain = trimmed.substring(atIdx + 1)
        val maskedLocal = when {
            local.length <= 1 -> "***"
            local.length == 2 -> "${local[0]}***"
            local.length == 3 -> "${local[0]}***${local[2]}"
            local.length <= 5 -> "${local.take(2)}***${local.last()}"
            else -> {
                val maskLen = 3
                val start = ((local.length - maskLen) / 2).coerceIn(2, local.length - maskLen - 1)
                local.substring(0, start) + "***" + local.substring(start + maskLen)
            }
        }
        return "$maskedLocal@$domain"
    }

    fun formatDateKey(date: Date = Date()): String {
        val formatter = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        return formatter.format(date)
    }

    fun formatCountdownToMidnight(): String {
        val now = Calendar.getInstance()
        val midnight = Calendar.getInstance().apply {
            add(Calendar.DAY_OF_YEAR, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val diffMillis = (midnight.timeInMillis - now.timeInMillis).coerceAtLeast(0L)
        val hours = diffMillis / (1000 * 60 * 60)
        val minutes = (diffMillis / (1000 * 60)) % 60
        return "${hours}h ${minutes}m until 12:00 AM reset"
    }

    fun formatTimestamp(millis: Long): String {
        if (millis <= 0L) return "Never"
        val formatter = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.US)
        return formatter.format(Date(millis))
    }

    fun sanitizeId(raw: String): String {
        return raw.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(100).ifBlank { "id_${System.currentTimeMillis()}" }
    }

    fun sha256Hex(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    const val GENESIS_LEDGER_HASH = "GENESIS_MINESAF_V1"

    /**
     * Computes deterministic SHA-256 hash for an append-only chained wallet/referral ledger entry.
     * Any client-side or database tampering with `deltaInr`, `balanceAfterInr`, `seqNumber`, or `refId`
     * breaks the hash chain and triggers a server-side security flag.
     */
    fun computeWalletLedgerHash(
        prevTxHash: String,
        userId: String,
        seqNumber: Long,
        txType: String,
        deltaInr: Long,
        balanceAfterInr: Long,
        refId: String
    ): String {
        val prev = prevTxHash.trim().ifBlank { GENESIS_LEDGER_HASH }
        val canonical = "$prev|$userId|$seqNumber|$txType|$deltaInr|$balanceAfterInr|${refId.trim()}"
        return sha256Hex(canonical)
    }

    fun normalizeAccessId(raw: String): String {
        return raw.trim()
            .uppercase(Locale.US)
            .replace(Regex("[^A-Z0-9_\\-]"), "")
            .take(32)
    }

    fun generateDefaultTeamAccessId(): String {
        val suffix = buildString(6) {
            repeat(6) {
                append(CODE_ALPHABET[secureRandom.nextInt(CODE_ALPHABET.length)])
            }
        }
        return "MM-$suffix"
    }

    fun generateDefaultTeamSecretCode(): String {
        return buildString(8) {
            repeat(8) {
                append(CODE_ALPHABET[secureRandom.nextInt(CODE_ALPHABET.length)])
            }
        }
    }

    fun teamAccessCodeHash(accessId: String, secretCode: String): String {
        val normId = normalizeAccessId(accessId)
        return sha256Hex("$normId:${secretCode.trim()}")
    }

    fun teamCodeMembershipDocId(ownerUid: String, memberUid: String): String {
        return "tm_${sanitizeId(ownerUid).take(24)}_${sanitizeId(memberUid).take(24)}"
    }

    fun teamMembershipDocId(email: String, password: String): String {
        val normalizedEmail = email.trim().lowercase(Locale.US)
        val passcodeHash = sha256Hex(password)
        return "inv_" + sha256Hex("$normalizedEmail:$passcodeHash").take(28)
    }

    fun extractTwoLetterInitials(name: String, email: String = ""): String {
        val parts = name.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
        val fromName = when {
            parts.size >= 2 -> "${parts[0].first().uppercaseChar()}${parts[1].first().uppercaseChar()}"
            parts.size == 1 && parts[0].length >= 2 -> parts[0].take(2).uppercase(Locale.US)
            parts.size == 1 -> parts[0].first().uppercaseChar().toString()
            else -> ""
        }
        if (fromName.length >= 2) return fromName.take(2)
        val local = email.substringBefore("@").replace(Regex("[^a-zA-Z0-9]"), "").uppercase(Locale.US)
        return (fromName + local).take(2).ifBlank { "OW" }
    }

    /**
     * Generates a unique Minesaf Subscription ID (e.g. `MSUB-20261129-A7F9C2`)
     * linked across `payment_records`, `users/{uid}`, and Admin Panel.
     */
    fun generateSubscriptionId(nowMillis: Long = System.currentTimeMillis()): String {
        val dateStamp = SimpleDateFormat("yyyyMMdd", Locale.US).format(Date(nowMillis))
        val suffix = buildString(6) {
            repeat(6) {
                append(CODE_ALPHABET[secureRandom.nextInt(CODE_ALPHABET.length)])
            }
        }
        return "MSUB-$dateStamp-$suffix"
    }

    /**
     * Generates a unique referral code in `SKR` + 6 uppercase alphanumeric chars using SecureRandom,
     * or legacy `<prefix>` + 4 digits when `msr`/`fsqnov` is explicitly requested.
     */
    fun generateReferralCode(uid: String, attempt: Int = 0, prefix: String = "SKR"): String {
        val cleanLower = prefix.trim().lowercase(Locale.US)
        return if (cleanLower == "msr" || cleanLower == "fsqnov") {
            val digits = if (attempt == 0 && uid.isNotBlank()) {
                val hash = MessageDigest.getInstance("SHA-256").digest(uid.toByteArray(Charsets.UTF_8))
                val num = (((hash[0].toInt() and 0xFF) shl 8) or (hash[1].toInt() and 0xFF)) % 9000 + 1000
                num
            } else {
                1000 + secureRandom.nextInt(9000)
            }
            "$cleanLower$digits"
        } else {
            val suffix = buildString(6) {
                repeat(6) {
                    append(CODE_ALPHABET[secureRandom.nextInt(CODE_ALPHABET.length)])
                }
            }
            "SKR$suffix"
        }
    }

    fun normalizeReferralCode(raw: String): String {
        val stripped = raw.trim().replace(Regex("[^A-Za-z0-9]"), "").take(12)
        if (stripped.isEmpty()) return ""
        return if (stripped.uppercase(Locale.US).startsWith("SKR")) {
            stripped.uppercase(Locale.US)
        } else {
            stripped.lowercase(Locale.US)
        }
    }

    fun isValidReferralCodeFormat(code: String): Boolean {
        val normalized = normalizeReferralCode(code)
        return Regex("^(SKR[A-Z0-9]{6}|(msr|fsqnov)[0-9]{4,6})$").matches(normalized)
    }

    fun isValidUpiId(upi: String): Boolean {
        val clean = upi.trim()
        return clean.length in 5..100 && Regex("^[a-zA-Z0-9._\\-]{2,}@[a-zA-Z0-9]{2,}$").matches(clean)
    }

    fun isValidIfsc(ifsc: String): Boolean {
        val clean = ifsc.trim().uppercase(Locale.US)
        return Regex("^[A-Z]{4}0[A-Z0-9]{6}$").matches(clean)
    }

    fun isValidBankAccount(accountNumber: String): Boolean {
        val clean = accountNumber.trim()
        return clean.length in 6..32 && clean.all { it.isDigit() }
    }

    fun formatDateShort(millis: Long): String {
        if (millis <= 0L) return "—"
        val formatter = SimpleDateFormat("dd MMM yyyy", Locale.US)
        return formatter.format(Date(millis))
    }

    /**
     * Formats integer INR values with accurate Indian Rupee symbol & Indian digit grouping
     * (e.g. ₹29, ₹99, ₹149, ₹189, ₹200, ₹299, ₹899, ₹1,000, ₹50,000).
     */
    fun formatInr(amount: Int): String = formatInr(amount.toLong())

    fun formatInr(amount: Long): String {
        val negative = amount < 0L
        val digits = kotlin.math.abs(amount).toString()
        val formatted = if (digits.length <= 3) {
            digits
        } else {
            val lastThree = digits.takeLast(3)
            val rest = digits.dropLast(3)
            val groupedRest = rest.reversed().chunked(2).joinToString(",").reversed()
            "$groupedRest,$lastThree"
        }
        return if (negative) "-₹$formatted" else "₹$formatted"
    }
}

