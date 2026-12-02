import { computed, shallowRef } from 'vue'
import { defineStore } from 'pinia'
import { loginRequest, type AuthUser, type LoginPayload } from '../api'

export const useAuthStore = defineStore('auth', () => {
  const currentUser = shallowRef<AuthUser | null>(null)
  const isSubmitting = shallowRef(false)

  const isAuthenticated = computed(() => currentUser.value !== null)

  async function login(payload: LoginPayload) {
    isSubmitting.value = true

    try {
      currentUser.value = await loginRequest(payload)
    } finally {
      isSubmitting.value = false
    }
  }

  function logout() {
    currentUser.value = null
  }

  return {
    currentUser,
    isAuthenticated,
    isSubmitting,
    login,
    logout,
  }
})
