import CryptoJS from 'crypto-js'

/**
 * 浏览器本地存储加密（AES + 每浏览器随机密钥）。
 *
 * 说明：这是“避免明文落盘”的客户端加密，不是端到端加密。
 * 密钥保存在同源 localStorage 中，因此同源 XSS、浏览器调试器或本机攻击者
 * 仍可读取密钥并解密；真正的传输安全请使用 HTTPS。
 */

const PREFIX = 'enc:v1:'
const KEY_STORAGE = 'aram3_storage_key'
const PEPPER = 'aram3::controller::storage::v1'

let memoryKey = ''

function getPassphrase() {
  try {
    let key = localStorage.getItem(KEY_STORAGE)
    if (!key) {
      key = CryptoJS.lib.WordArray.random(32).toString(CryptoJS.enc.Hex)
      localStorage.setItem(KEY_STORAGE, key)
    }
    return key + PEPPER
  } catch (e) {
    // localStorage 不可用时退化为当前页面内存密钥（刷新后旧数据不可解）
    if (!memoryKey) {
      memoryKey = CryptoJS.lib.WordArray.random(32).toString(CryptoJS.enc.Hex)
    }
    return memoryKey + PEPPER
  }
}

export function encryptString(plain) {
  if (plain == null) {
    return plain
  }
  try {
    return PREFIX + CryptoJS.AES.encrypt(String(plain), getPassphrase()).toString()
  } catch (e) {
    return plain
  }
}

export function decryptString(stored) {
  if (stored == null) {
    return null
  }
  const raw = String(stored)
  // 兼容旧版本明文数据
  if (!raw.startsWith(PREFIX)) {
    return raw
  }
  try {
    const text = CryptoJS.AES.decrypt(raw.slice(PREFIX.length), getPassphrase())
      .toString(CryptoJS.enc.Utf8)
    return text || null
  } catch (e) {
    return null
  }
}

export function isEncrypted(stored) {
  return typeof stored === 'string' && stored.startsWith(PREFIX)
}

export function readSecureJson(storageKey) {
  try {
    const raw = localStorage.getItem(storageKey)
    if (!raw) {
      return null
    }
    const text = decryptString(raw)
    if (!text) {
      localStorage.removeItem(storageKey)
      return null
    }
    let value
    try {
      value = JSON.parse(text)
    } catch (e) {
      localStorage.removeItem(storageKey)
      return null
    }
    // 旧版本明文数据在首次读取时自动迁移为密文
    if (!isEncrypted(raw)) {
      try {
        localStorage.setItem(storageKey, encryptString(JSON.stringify(value)))
      } catch (e) {
        // ignore
      }
    }
    return value
  } catch (e) {
    return null
  }
}

export function writeSecureJson(storageKey, value) {
  try {
    localStorage.setItem(storageKey, encryptString(JSON.stringify(value)))
  } catch (e) {
    // ignore quota / private mode errors
  }
}

export function removeSecure(storageKey) {
  try {
    localStorage.removeItem(storageKey)
  } catch (e) {
    // ignore
  }
}
