import type { Handle, RemixNode } from 'remix/component'

import { routes } from '../routes.ts'
import { APP_NAME, Document } from './document.tsx'
import { Check, ListTodo } from './icons.tsx'

export interface AppLayoutProps {
  title?: string
  children?: RemixNode
}

/**
 * The document with the sidebar (a top bar on narrow screens), ported from sandbox-dioxus
 * (`components/layout.rs`). Every page but "Page not found" uses it.
 */
export function AppLayout(handle: Handle<AppLayoutProps>) {
  return () => (
    <Document title={handle.props.title}>
      <div class="min-h-screen">
        <aside class="relative border-b bg-sidebar px-4 py-3 md:fixed md:inset-y-0 md:left-0 md:w-56 md:border-r md:border-b-0 md:p-5">
          <a
            href={routes.home.href()}
            class="inline-flex items-center gap-2.5 text-lg font-bold tracking-tight text-foreground"
          >
            <span class="grid size-7 place-items-center rounded-lg bg-brand text-brand-foreground">
              <Check size={18} strokeWidth={3} />
            </span>
            <span>{APP_NAME}</span>
          </a>
          <nav class="mt-8 max-md:absolute max-md:top-2.5 max-md:right-4 max-md:mt-0">
            <a
              href={routes.home.href()}
              class="inline-flex items-center gap-2 rounded-md px-2.5 py-2 text-sm font-medium text-secondary-foreground hover:bg-secondary"
            >
              <ListTodo size={17} />
              Tasks
            </a>
          </nav>
        </aside>
        <main class="min-h-screen md:ml-56">{handle.props.children}</main>
      </div>
    </Document>
  )
}
