import type { Handle } from 'remix/component'
import type { JsTask } from '#shared'

import { routes } from '../routes.ts'
import { button, card } from '../ui/classes.ts'
import { ListTodo, Plus } from '../ui/icons.tsx'
import { AppLayout } from '../ui/layout.tsx'
import { PageContent } from '../ui/page.tsx'
import { DeleteTaskButton, StatusBadge } from '../ui/tasks.tsx'

export interface TaskListPageProps {
  tasks: JsTask[]
  csrfToken: string
}

/** `/`: all tasks, newest first. Ported from sandbox-dioxus (`pages/task_list.rs`). */
export function TaskListPage(handle: Handle<TaskListPageProps>) {
  return () => {
    let { tasks, csrfToken } = handle.props
    return (
      <AppLayout>
        <PageContent>
          <div class="mb-6 flex items-center justify-between gap-4">
            <div>
              <h1 class="mb-1 text-2xl font-bold text-foreground">Tasks</h1>
              <p class="m-0 text-sm text-muted-foreground">Create and manage your tasks.</p>
            </div>
            <a href={routes.tasks.new.href()} class={button()}>
              <Plus size={17} />
              New task
            </a>
          </div>
          <div class={card('rounded-lg')}>
            {tasks.length === 0 ? <EmptyState /> : <TaskTable tasks={tasks} csrfToken={csrfToken} />}
          </div>
        </PageContent>
      </AppLayout>
    )
  }
}

export function EmptyState() {
  return () => (
    <div class="flex min-h-56 flex-col items-center justify-center p-8 text-center">
      <ListTodo size={32} class="mb-3 text-muted-foreground" />
      <h2 class="mb-1 text-base font-semibold">No tasks yet</h2>
      <p class="mb-4 text-sm text-muted-foreground">Create a task to get started.</p>
      <a href={routes.tasks.new.href()} class={button('outline')}>
        Create task
      </a>
    </div>
  )
}

function TaskTable(handle: Handle<TaskListPageProps>) {
  return () => (
    <div class="relative w-full overflow-x-auto">
      <table class="w-full text-sm">
        <thead>
          <tr class="border-b bg-muted/30">
            <th class="h-10 py-0 pr-2 pl-5 text-left align-middle font-medium whitespace-nowrap text-foreground">
              Task
            </th>
            <th class="h-10 px-2 text-left align-middle font-medium whitespace-nowrap text-foreground">Status</th>
            <th class="h-10 py-0 pr-4 pl-2 text-right align-middle">
              <span class="sr-only">Actions</span>
            </th>
          </tr>
        </thead>
        <tbody id="tasks" class="[&_tr:last-child]:border-0">
          {handle.props.tasks.map((task) => (
            <tr key={task.id} id={`task_${task.id}`} class="border-b transition-colors hover:bg-muted/50">
              <td class="max-w-0 py-2 pr-2 pl-5 align-middle">
                <a href={routes.tasks.show.href({ id: task.id })} class="grid gap-1">
                  <strong class="truncate font-medium text-foreground hover:text-primary">{task.title}</strong>
                  {task.description && (
                    <span class="truncate text-xs text-muted-foreground">{task.description}</span>
                  )}
                </a>
              </td>
              <td class="p-2 align-middle whitespace-nowrap">
                <StatusBadge task={task} />
              </td>
              <td class="py-2 pr-4 pl-2 text-right align-middle whitespace-nowrap">
                <DeleteTaskButton task={task} csrfToken={handle.props.csrfToken} variant="icon" />
              </td>
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  )
}
