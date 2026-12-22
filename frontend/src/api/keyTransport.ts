import { api } from './client';
import type { AiPublicKeyDto } from './types';

/**
 * Encrypts AI API keys before they leave the browser: RSA-OAEP (SHA-256) with
 * the backend's public key, so the plaintext key never travels unencrypted.
 */

let cachedPublicKey: CryptoKey | null = null;

export const MAX_KEY_BYTES = 150; // RSA-2048/OAEP-SHA256 fits ~190 bytes; keep margin

async function getPublicKey(): Promise<CryptoKey> {
  if (cachedPublicKey) {
    return cachedPublicKey;
  }
  const dto = await api<AiPublicKeyDto>('/api/ai/public-key');
  const binary = Uint8Array.from(atob(dto.publicKey), (c) => c.charCodeAt(0));
  cachedPublicKey = await crypto.subtle.importKey(
    'spki',
    binary,
    { name: 'RSA-OAEP', hash: 'SHA-256' },
    false,
    ['encrypt'],
  );
  return cachedPublicKey;
}

/** Encrypts a plaintext API key for transport; returns the base64 ciphertext. */
export async function encryptKeyForTransport(plaintext: string): Promise<string> {
  if (new TextEncoder().encode(plaintext).length > MAX_KEY_BYTES) {
    throw new Error(`API Key 过长（最多 ${MAX_KEY_BYTES} 字节）`);
  }
  const key = await getPublicKey();
  const encrypted = await crypto.subtle.encrypt(
    { name: 'RSA-OAEP' },
    key,
    new TextEncoder().encode(plaintext),
  );
  return btoa(String.fromCharCode(...new Uint8Array(encrypted)));
}
