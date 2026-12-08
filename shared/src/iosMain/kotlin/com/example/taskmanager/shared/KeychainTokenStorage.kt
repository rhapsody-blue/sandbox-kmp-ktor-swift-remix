@file:OptIn(ExperimentalForeignApi::class)

package com.example.taskmanager.shared

import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.alloc
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.readBytes
import kotlinx.cinterop.usePinned
import kotlinx.cinterop.value
import platform.CoreFoundation.CFDictionaryAddValue
import platform.CoreFoundation.CFDictionaryCreateMutable
import platform.CoreFoundation.CFMutableDictionaryRef
import platform.CoreFoundation.CFRelease
import platform.CoreFoundation.CFTypeRef
import platform.CoreFoundation.CFTypeRefVar
import platform.CoreFoundation.kCFBooleanTrue
import platform.CoreFoundation.kCFTypeDictionaryKeyCallBacks
import platform.CoreFoundation.kCFTypeDictionaryValueCallBacks
import platform.Foundation.CFBridgingRelease
import platform.Foundation.CFBridgingRetain
import platform.Foundation.NSData
import platform.Foundation.create
import platform.Security.SecItemAdd
import platform.Security.SecItemCopyMatching
import platform.Security.SecItemDelete
import platform.Security.errSecSuccess
import platform.Security.kSecAttrAccessible
import platform.Security.kSecAttrAccessibleAfterFirstUnlockThisDeviceOnly
import platform.Security.kSecAttrAccount
import platform.Security.kSecAttrService
import platform.Security.kSecClass
import platform.Security.kSecClassGenericPassword
import platform.Security.kSecMatchLimit
import platform.Security.kSecMatchLimitOne
import platform.Security.kSecReturnData
import platform.Security.kSecValueData

/**
 * A [TokenStorage] in the Keychain: one generic password item ([service], account `session`)
 * holding the [StoredSession] JSON, readable after the first unlock and never synced or backed up
 * to another device. Written in Kotlin because Swift export can't implement Kotlin interfaces in Swift.
 */
class KeychainTokenStorage(private val service: String) : TokenStorage {
    override fun load(): StoredSession? = memScoped {
        val result = alloc<CFTypeRefVar>()
        val status = withQuery({ query ->
            CFDictionaryAddValue(query, kSecReturnData, kCFBooleanTrue)
            CFDictionaryAddValue(query, kSecMatchLimit, kSecMatchLimitOne)
        }) { query -> SecItemCopyMatching(query, result.ptr) }
        if (status != errSecSuccess) return null
        val data = CFBridgingRelease(result.value) as? NSData ?: return null
        val bytes = data.bytes?.readBytes(data.length.toInt()) ?: return null
        StoredSession.fromJsonOrNull(bytes.decodeToString())
    }

    override fun save(session: StoredSession) {
        clear()
        val bytes = session.toJson().encodeToByteArray()
        val data = bytes.usePinned { NSData.create(bytes = it.addressOf(0), length = bytes.size.toULong()) }
        val dataRef = CFBridgingRetain(data)
        try {
            withQuery({ query ->
                CFDictionaryAddValue(query, kSecValueData, dataRef)
                CFDictionaryAddValue(query, kSecAttrAccessible, kSecAttrAccessibleAfterFirstUnlockThisDeviceOnly)
            }) { query -> SecItemAdd(query, null) }
        } finally {
            CFRelease(dataRef)
        }
    }

    override fun clear() {
        withQuery({}) { query -> SecItemDelete(query) }
    }

    /** Runs [block] with a query for this item, extended by [extra]. */
    private inline fun <T> withQuery(
        extra: (CFMutableDictionaryRef?) -> Unit,
        block: (CFMutableDictionaryRef?) -> T,
    ): T {
        val serviceRef: CFTypeRef? = CFBridgingRetain(service)
        val accountRef: CFTypeRef? = CFBridgingRetain(ACCOUNT)
        val query =
            CFDictionaryCreateMutable(null, 0, kCFTypeDictionaryKeyCallBacks.ptr, kCFTypeDictionaryValueCallBacks.ptr)
        try {
            CFDictionaryAddValue(query, kSecClass, kSecClassGenericPassword)
            CFDictionaryAddValue(query, kSecAttrService, serviceRef)
            CFDictionaryAddValue(query, kSecAttrAccount, accountRef)
            extra(query)
            return block(query)
        } finally {
            CFRelease(query)
            CFRelease(serviceRef)
            CFRelease(accountRef)
        }
    }

    private companion object {
        const val ACCOUNT = "session"
    }
}
