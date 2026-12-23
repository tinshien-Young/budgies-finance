import { describe, it, expect, beforeEach, afterEach, vi } from 'vitest'
import { ApiError, api, request } from '../apiClient'

function jsonResponse(body: unknown, init: ResponseInit = {}) {
  return new Response(JSON.stringify(body), {
    status: 200,
    headers: { 'Content-Type': 'application/json' },
    ...init,
  })
}

describe('apiClient', () => {
  let fetchMock: ReturnType<typeof vi.fn>

  beforeEach(() => {
    fetchMock = vi.fn()
    vi.stubGlobal('fetch', fetchMock)
  })

  afterEach(() => {
    vi.unstubAllGlobals()
  })

  it('sends session cookies so Spring Boot sees the session', async () => {
    fetchMock.mockResolvedValue(jsonResponse({ ok: true }))

    await request('/api/thing')

    const [, config] = fetchMock.mock.calls[0]
    expect(config.credentials).toBe('include')
  })

  it('merges caller headers with the defaults instead of replacing them', async () => {
    fetchMock.mockResolvedValue(jsonResponse({}))

    await request('/api/thing', { headers: { 'X-Trace-Id': 'abc123' } })

    const [, config] = fetchMock.mock.calls[0]
    expect(config.headers).toEqual({
      'Content-Type': 'application/json',
      Accept: 'application/json',
      'X-Trace-Id': 'abc123',
    })
  })

  it('lets a caller deliberately override a default header', async () => {
    fetchMock.mockResolvedValue(jsonResponse({}))

    await request('/api/upload', { headers: { 'Content-Type': 'text/csv' } })

    const [, config] = fetchMock.mock.calls[0]
    expect((config.headers as Record<string, string>)['Content-Type']).toBe('text/csv')
    expect((config.headers as Record<string, string>).Accept).toBe('application/json')
  })

  it('keeps the method when headers are also supplied', async () => {
    fetchMock.mockResolvedValue(jsonResponse({}))

    await request('/api/thing', { method: 'DELETE', headers: { 'X-Trace-Id': 'abc123' } })

    const [, config] = fetchMock.mock.calls[0]
    expect(config.method).toBe('DELETE')
    expect(config.credentials).toBe('include')
  })

  it('returns the parsed body on success', async () => {
    fetchMock.mockResolvedValue(jsonResponse({ id: 7, name: 'Everyday Checking' }))

    await expect(request('/api/accounts')).resolves.toEqual({ id: 7, name: 'Everyday Checking' })
  })

  it('returns an empty object for 204 without reading the body', async () => {
    const response = new Response(null, { status: 204 })
    const jsonSpy = vi.spyOn(response, 'json')
    fetchMock.mockResolvedValue(response)

    await expect(request('/api/accounts/1')).resolves.toEqual({})
    expect(jsonSpy).not.toHaveBeenCalled()
  })

  it('throws ApiError carrying the status and payload', async () => {
    fetchMock.mockResolvedValue(
      jsonResponse({ message: 'Authentication is required.' }, { status: 401 }),
    )

    const error = await request('/api/alerts').catch((e) => e)

    expect(error).toBeInstanceOf(ApiError)
    expect(error.status).toBe(401)
    expect(error.message).toBe('Authentication is required.')
    expect(error.data).toEqual({ message: 'Authentication is required.' })
  })

  it('falls back to the error field, then to a generic message', async () => {
    fetchMock.mockResolvedValue(jsonResponse({ error: 'Conflict' }, { status: 409 }))
    await expect(request('/api/accounts')).rejects.toThrow('Conflict')

    fetchMock.mockResolvedValue(jsonResponse({}, { status: 500 }))
    await expect(request('/api/accounts')).rejects.toThrow('HTTP error 500')
  })

  it('still throws ApiError when the error body is not JSON', async () => {
    fetchMock.mockResolvedValue(new Response('<html>502</html>', { status: 502 }))

    const error = await request('/api/accounts').catch((e) => e)

    expect(error).toBeInstanceOf(ApiError)
    expect(error.status).toBe(502)
    expect(error.message).toBe('HTTP error 502')
    expect(error.data).toBeNull()
  })

  describe('verb helpers', () => {
    beforeEach(() => fetchMock.mockResolvedValue(jsonResponse({})))

    it.each([
      ['get', 'GET'],
      ['delete', 'DELETE'],
    ] as const)('%s issues a %s with no body', async (method, verb) => {
      await api[method]('/api/thing')

      const [url, config] = fetchMock.mock.calls[0]
      expect(url).toBe('/api/thing')
      expect(config.method).toBe(verb)
      expect(config.body).toBeUndefined()
    })

    it.each([
      ['post', 'POST'],
      ['put', 'PUT'],
      ['patch', 'PATCH'],
    ] as const)('%s serialises its body', async (method, verb) => {
      await api[method]('/api/thing', { name: 'Groceries' })

      const [, config] = fetchMock.mock.calls[0]
      expect(config.method).toBe(verb)
      expect(config.body).toBe('{"name":"Groceries"}')
      expect((config.headers as Record<string, string>)['Content-Type']).toBe('application/json')
    })

    it('omits the body when none is given', async () => {
      await api.post('/api/auth/logout')

      const [, config] = fetchMock.mock.calls[0]
      expect(config.body).toBeUndefined()
    })
  })
})
