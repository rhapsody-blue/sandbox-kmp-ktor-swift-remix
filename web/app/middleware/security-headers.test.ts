import * as assert from 'remix/assert'
import { describe, it } from 'remix/test'

import { routes } from '../routes.ts'
import { createTestApp } from '../testing.ts'
import { SECURITY_HEADERS } from './security-headers.ts'

const CSP =
  "default-src 'none'; style-src 'self'; img-src 'self'; form-action 'self'; base-uri 'none'; frame-ancestors 'none'"

function assertSecurityHeaders(response: Response) {
  for (const [name, value] of Object.entries(SECURITY_HEADERS)) {
    assert.equal(response.headers.get(name), value, name)
  }
}

describe('security headers', () => {
  it('sends the headers and the CSP with pages, including error pages', async () => {
    const app = createTestApp()
    for (const path of [routes.home.href(), routes.tasks.new.href(), '/nope']) {
      const { response } = await app.get(path)
      assertSecurityHeaders(response)
      assert.equal(response.headers.get('Content-Security-Policy'), CSP, path)
    }
  })

  it('sends the headers with redirects and static files', async () => {
    const app = createTestApp()
    const created = await app.post(routes.tasks.create.href(), { title: 'Redirect me', description: '' })
    assert.equal(created.status, 303)
    assertSecurityHeaders(created.response)

    const favicon = await app.get('/favicon.svg')
    assert.equal(favicon.status, 200)
    assertSecurityHeaders(favicon.response)
    assert.equal(favicon.response.headers.get('Content-Security-Policy'), null)
  })
})
