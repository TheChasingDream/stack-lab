import { beforeEach, describe, expect, it } from 'vitest'
import { attachCsrfHeader, getCsrfToken, setCsrfToken } from '../csrf'

describe('csrf token store', () => {
  beforeEach(() => {
    setCsrfToken('')
  })

  it('returns empty by default and after reset', () => {
    expect(getCsrfToken()).toBe('')
    setCsrfToken('abc')
    expect(getCsrfToken()).toBe('abc')
    setCsrfToken(null)
    expect(getCsrfToken()).toBe('')
  })

  it('attaches header only to unsafe methods', () => {
    setCsrfToken('tok')

    const post = attachCsrfHeader({ method: 'post', headers: {} })
    expect(post.headers['X-CSRF-Token']).toBe('tok')

    const del = attachCsrfHeader({ method: 'DELETE' })
    expect(del.headers['X-CSRF-Token']).toBe('tok')

    const get = attachCsrfHeader({ method: 'get', headers: {} })
    expect(get.headers['X-CSRF-Token']).toBeUndefined()

    const noMethod = attachCsrfHeader({})
    expect(noMethod.headers).toBeUndefined()
  })

  it('does not attach header when token is empty', () => {
    const post = attachCsrfHeader({ method: 'post', headers: {} })
    expect(post.headers['X-CSRF-Token']).toBeUndefined()
  })
})
