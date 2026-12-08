import { del, get, post, route } from 'remix/routes'

export const routes = route({
  assets: get('/assets/*path'),
  home: get('/'),
  createTask: post('/tasks'),
  destroyTask: del('/tasks/:id'),
})
