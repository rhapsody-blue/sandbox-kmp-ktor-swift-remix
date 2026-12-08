import { get, resources, route } from 'remix/routes'

export const routes = route({
  assets: get('/assets/*path'),
  // The task list lives at `/`, so `tasks` has no `index`.
  home: get('/'),
  tasks: resources('/tasks', { only: ['new', 'create', 'show', 'edit', 'update', 'destroy'] }),
})
