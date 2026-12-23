import { describe, it, expect } from 'vitest'
import {
  PASSWORD_MIN_LENGTH,
  PASSWORD_MAX_LENGTH,
  REQUIRED_CHARACTER_CLASSES,
  countCharacterClasses,
  isValidEmail,
  validateCredentials,
  validateNewPassword,
  validateProfile,
} from '../validation'

// These rules are a client-side copy of the backend PasswordPolicy. If the two
// drift, a user passes validation here and is rejected by the server, so the
// boundaries are pinned deliberately.

describe('isValidEmail', () => {
  it.each(['a@b.co', 'first.last@example.com', 'user+tag@sub.domain.org'])(
    'accepts %s',
    (email) => expect(isValidEmail(email)).toBe(true),
  )

  it.each(['', 'plainaddress', 'no@domain', '@example.com', 'user@.com', 'a b@example.com'])(
    'rejects %s',
    (email) => expect(isValidEmail(email)).toBe(false),
  )

  it('ignores surrounding whitespace', () => {
    expect(isValidEmail('  user@example.com  ')).toBe(true)
  })
})

describe('countCharacterClasses', () => {
  it('counts each distinct class once', () => {
    expect(countCharacterClasses('abc')).toBe(1)
    expect(countCharacterClasses('abcABC')).toBe(2)
    expect(countCharacterClasses('abcABC123')).toBe(3)
    expect(countCharacterClasses('abcABC123!')).toBe(4)
  })

  it('treats whitespace as belonging to no class', () => {
    expect(countCharacterClasses('   ')).toBe(0)
    expect(countCharacterClasses('abc def')).toBe(1)
  })

  it('counts non-letter, non-digit characters as special', () => {
    expect(countCharacterClasses('!@#$%')).toBe(1)
  })

  it('classifies caseless letters as lowercase rather than special', () => {
    // 'の' has no distinct upper/lower form, so ch === ch.toUpperCase() is true
    // for it. This pins the current behaviour of the isLetter branch.
    expect(countCharacterClasses('のの')).toBe(1)
  })
})

describe('validateCredentials', () => {
  it('requires both fields', () => {
    expect(validateCredentials('', 'Password1!')).toMatch(/enter your email and password/i)
    expect(validateCredentials('user@example.com', '')).toMatch(/enter your email and password/i)
  })

  it('rejects a malformed email', () => {
    expect(validateCredentials('not-an-email', 'Password1!')).toMatch(/valid email/i)
  })

  it('enforces length but not complexity on sign-in', () => {
    const simpleButLongEnough = 'a'.repeat(PASSWORD_MIN_LENGTH)
    expect(validateCredentials('user@example.com', simpleButLongEnough)).toBeNull()
  })

  it('rejects a password below the minimum length', () => {
    const tooShort = 'a'.repeat(PASSWORD_MIN_LENGTH - 1)
    expect(validateCredentials('user@example.com', tooShort)).toMatch(/between/i)
  })

  it('accepts valid credentials', () => {
    expect(validateCredentials('user@example.com', 'Password123!')).toBeNull()
  })
})

describe('validateNewPassword', () => {
  it('accepts a password at the minimum length with enough classes', () => {
    expect(validateNewPassword('Abcdefg1')).toBeNull()
  })

  it('accepts a password at the maximum length', () => {
    const atMax = 'Aa1' + 'b'.repeat(PASSWORD_MAX_LENGTH - 3)
    expect(atMax).toHaveLength(PASSWORD_MAX_LENGTH)
    expect(validateNewPassword(atMax)).toBeNull()
  })

  it('rejects one character over the maximum', () => {
    const overMax = 'Aa1' + 'b'.repeat(PASSWORD_MAX_LENGTH - 2)
    expect(validateNewPassword(overMax)).toMatch(/between/i)
  })

  it(`rejects fewer than ${REQUIRED_CHARACTER_CLASSES} character classes`, () => {
    // Long enough, but only lowercase + digit.
    expect(validateNewPassword('abcdefg1')).toMatch(/at least/i)
  })

  it('reports length before complexity when both fail', () => {
    expect(validateNewPassword('ab1')).toMatch(/between/i)
  })
})

describe('validateProfile', () => {
  it('requires a non-blank name', () => {
    expect(validateProfile('', 'user@example.com')).toMatch(/enter your name/i)
    expect(validateProfile('   ', 'user@example.com')).toMatch(/enter your name/i)
  })

  it('requires a valid email', () => {
    expect(validateProfile('Ada', 'nope')).toMatch(/valid email/i)
  })

  it('accepts a valid profile', () => {
    expect(validateProfile('Ada Lovelace', 'ada@example.com')).toBeNull()
  })
})
