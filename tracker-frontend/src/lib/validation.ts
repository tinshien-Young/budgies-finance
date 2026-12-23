// Auth input rules, kept in sync with the backend PasswordPolicy / DTOs.

export const PASSWORD_MIN_LENGTH = 8
export const PASSWORD_MAX_LENGTH = 128
export const REQUIRED_CHARACTER_CLASSES = 3

const EMAIL_PATTERN = /^[^\s@]+@[^\s@]+\.[^\s@]+$/

export function isValidEmail(email: string): boolean {
  return EMAIL_PATTERN.test(email.trim())
}

// Distinct classes present among: uppercase, lowercase, digit, special.
// Whitespace is allowed but belongs to no class.
export function countCharacterClasses(password: string): number {
  let upper = false
  let lower = false
  let digit = false
  let special = false

  for (const ch of password) {
    if (/\s/.test(ch)) {
      continue
    }
    if (/[0-9]/.test(ch)) {
      digit = true
      continue
    }
    const isLetter = ch.toLowerCase() !== ch.toUpperCase()
    if (isLetter) {
      if (ch === ch.toUpperCase()) {
        upper = true
      } else {
        lower = true
      }
    } else {
      special = true
    }
  }

  return [upper, lower, digit, special].filter(Boolean).length
}

function passwordLengthError(password: string): string | null {
  if (password.length < PASSWORD_MIN_LENGTH || password.length > PASSWORD_MAX_LENGTH) {
    return `Password must be between ${PASSWORD_MIN_LENGTH} and ${PASSWORD_MAX_LENGTH} characters.`
  }
  return null
}

// Login: email format + password length only (no complexity check on sign-in).
export function validateCredentials(email: string, password: string): string | null {
  if (!email || !password) {
    return 'Please enter your email and password.'
  }
  if (!isValidEmail(email)) {
    return 'Please enter a valid email address.'
  }
  return passwordLengthError(password)
}

// Profile update: name required, email well-formed.
export function validateProfile(name: string, email: string): string | null {
  if (!name.trim()) {
    return 'Please enter your name.'
  }
  if (!isValidEmail(email)) {
    return 'Please enter a valid email address.'
  }
  return null
}

// Registration / password change: length + character-class mix.
export function validateNewPassword(password: string): string | null {
  const lengthError = passwordLengthError(password)
  if (lengthError) {
    return lengthError
  }
  if (countCharacterClasses(password) < REQUIRED_CHARACTER_CLASSES) {
    return `Password must contain at least ${REQUIRED_CHARACTER_CLASSES} of: uppercase letter, lowercase letter, digit, special character.`
  }
  return null
}
