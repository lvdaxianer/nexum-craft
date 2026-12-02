import { computed, shallowRef } from 'vue'
import { defineStore } from 'pinia'
import { loginRequest, type AuthUser, type LoginPayload } from '../api'

const AUTH_STORAGE_KEY = 'nexum-craft.mock-user'

function readStoredUser(): AuthUser | null {
  if (typeof window === 'undefined') return null

  const value = window.localStorage.getItem(AUTH_STORAGE_KEY)
  if (!value) return null

  try {
    return JSON.parse(value) as AuthUser
  } catch {
    window.localStorage.removeItem(AUTH_STORAGE_KEY)
    return null
  }
}

export const useAuthStore = defineStore('auth', () => {
  const currentUser = shallowRef<AuthUser | null>(readStoredUser())
  const isSubmitting = shallowRef(false)

  const isAuthenticated = computed(() => currentUser.value !== null)

  async function login(payload: LoginPayload) {
    isSubmitting.value = true

    try {
      currentUser.value = await loginRequest(payload)
      window.localStorage.setItem(AUTH_STORAGE_KEY, JSON.stringify(currentUser.value))
    } finally {
      isSubmitting.value = false
    }
  }

  function logout() {
    currentUser.value = null
    window.localStorage.removeItem(AUTH_STORAGE_KEY)
  }

  return {
    currentUser,
    isAuthenticated,
    isSubmitting,
    login,
    logout,
  }
})
