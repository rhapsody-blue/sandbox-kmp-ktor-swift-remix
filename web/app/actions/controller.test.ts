import * as assert from 'remix/assert'
import { describe, it } from 'remix/test'

import { router } from '../router.ts'
import { routes } from '../routes.ts'

function post(path: string, fields: Record<string, string>) {
  return router.fetch(
    new Request(new URL(path, 'http://localhost'), {
      method: 'POST',
      body: new URLSearchParams(fields),
    }),
  )
}

describe('root controller', () => {
  it('GET / lists tasks from shared', async () => {
    let response = await router.fetch(new URL(routes.home.href(), 'http://localhost'))

    assert.equal(response.status, 200)
    assert.match(await response.text(), /Prepare project proposal/)
  })

  it('POST /tasks with a blank title re-renders with 422', async () => {
    let response = await post(routes.createTask.href(), { title: '  ' })

    assert.equal(response.status, 422)
    assert.match(await response.text(), /Title is required/)
  })

  it('POST /tasks redirects with 303', async () => {
    let response = await post(routes.createTask.href(), { title: 'Write tests' })

    assert.equal(response.status, 303)
    assert.equal(response.headers.get('Location'), '/')
  })

  it('DELETE via _method on an unknown task returns 404', async () => {
    let response = await post(routes.destroyTask.href({ id: 'missing' }), { _method: 'DELETE' })

    assert.equal(response.status, 404)
  })

  it('unknown URLs return 404', async () => {
    let response = await router.fetch(new URL('/nope', 'http://localhost'))

    assert.equal(response.status, 404)
  })
})
