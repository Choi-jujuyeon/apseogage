export { authApi } from './api'
export type { LoginResponse, SignupResponse, EmailAvailabilityResponse } from './api'
export { useSession, SESSION_STORAGE_KEY, readPersisted, refreshSession, restoreSession } from './session'
export type { SessionUser, SessionTokens } from './session'
export { useSessionRestore } from './useSessionRestore'
export {
  authFailure,
  passwordRules,
  resetTokenFromLocation,
  takeResetTokenFromLocation,
  useConfirmPasswordReset,
  useEmailAvailability,
  useLogin,
  useLogout,
  useRequestPasswordReset,
  useResetRequest,
  useSignup,
} from './useLocalAuth'
export type { AuthFailure, LoginInput, SignupInput } from './useLocalAuth'
