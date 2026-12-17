import { apiClient } from './index'

const AES_KEY_LENGTH = 256
const IV_LENGTH = 12
const NONCE_LENGTH = 24

export interface PasswordKeyResponse {
  keyId: string
  algorithm: 'RSA-OAEP-256'
  publicKey: string
}

export interface EncryptedPassword {
  keyId: string
  encryptedKey: string
  iv: string
  ciphertext: string
}

let passwordKeyPromise: Promise<PasswordKeyResponse> | null = null

/**
 * 获取当前服务端密码加密公钥。
 *
 * @returns 公钥版本与 SPKI 公钥
 * @author lvdaxianer@yeah.net
 * @date 2026-12-17
 */
export function getPasswordKey(): Promise<PasswordKeyResponse> {
  if (!passwordKeyPromise) {
    passwordKeyPromise = apiClient
      .get<PasswordKeyResponse>('/auth/password-key', { skipAuth: true, skipRefresh: true })
      .catch((error) => {
        passwordKeyPromise = null
        throw error
      })
  }
  return passwordKeyPromise
}

/**
 * 使用服务端 RSA-OAEP 公钥封装 AES-GCM 密码载荷。
 *
 * @param password 原始密码，仅在当前调用内存中使用
 * @param key 服务端公钥响应
 * @returns 不包含明文密码的加密载荷
 * @author lvdaxianer@yeah.net
 * @date 2026-12-17
 */
export async function encryptPassword(password: string, key: PasswordKeyResponse): Promise<EncryptedPassword> {
  const rsaKey = await crypto.subtle.importKey(
    'spki',
    fromBase64(key.publicKey),
    { name: 'RSA-OAEP', hash: 'SHA-256' },
    false,
    ['encrypt'],
  )
  const aesKey = await crypto.subtle.generateKey(
    { name: 'AES-GCM', length: AES_KEY_LENGTH },
    true,
    ['encrypt'],
  )
  const iv = crypto.getRandomValues(new Uint8Array(IV_LENGTH))
  const nonce = toBase64(crypto.getRandomValues(new Uint8Array(NONCE_LENGTH)))
  const plaintext = new TextEncoder().encode(JSON.stringify({
    password,
    issuedAt: Date.now(),
    nonce,
  }))
  const ciphertext = await crypto.subtle.encrypt({ name: 'AES-GCM', iv }, aesKey, plaintext)
  const rawAesKey = await crypto.subtle.exportKey('raw', aesKey)
  const encryptedKey = await crypto.subtle.encrypt({ name: 'RSA-OAEP' }, rsaKey, rawAesKey)

  return {
    keyId: key.keyId,
    encryptedKey: toBase64(new Uint8Array(encryptedKey)),
    iv: toBase64(iv),
    ciphertext: toBase64(new Uint8Array(ciphertext)),
  }
}

/**
 * 加密密码并读取当前服务端公钥。
 *
 * @param password 原始密码
 * @returns 不包含明文密码的加密载荷
 * @author lvdaxianer@yeah.net
 * @date 2026-12-17
 */
export async function encryptPasswordWithCurrentKey(password: string): Promise<EncryptedPassword> {
  return encryptPassword(password, await getPasswordKey())
}

/**
 * 清理公钥缓存，供登出、轮换或测试边界使用。
 *
 * @returns void
 * @author lvdaxianer@yeah.net
 * @date 2026-12-17
 */
export function clearPasswordKeyCache() {
  passwordKeyPromise = null
}

function toBase64(value: Uint8Array) {
  let binary = ''
  for (const byte of value) binary += String.fromCharCode(byte)
  return btoa(binary)
}

function fromBase64(value: string) {
  const binary = atob(value)
  const bytes = new Uint8Array(binary.length)
  for (let index = 0; index < binary.length; index += 1) bytes[index] = binary.charCodeAt(index)
  return bytes
}
