import type { Handle, RemixNode } from 'remix/component'

import { currentAccount } from '../middleware/auth.ts'
import { routes } from '../routes.ts'
import { button } from './classes.ts'
import { APP_NAME, Document } from './document.tsx'
import { Check, ListTodo, LogOut } from './icons.tsx'
import { CsrfField } from './tasks.tsx'

export interface AppLayoutProps {
  title?: string
  children?: RemixNode
}

/**
 * The document with the sidebar (a top bar on narrow screens), ported from sandbox-dioxus
 * (`components/layout.rs`). Every page but "Page not found" and the login page uses it. The account
 * section (from sandbox-bun-hono-react-router) shows the request's signed-in user.
 */
export function AppLayout(handle: Handle<AppLayoutProps>) {
  return () => {
    const account = currentAccount()
    return (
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
            {account && (
              <div class="mt-8 border-t pt-4 md:absolute md:inset-x-5 md:bottom-5">
                <p class="mb-2 truncate text-xs text-muted-foreground">
                  Signed in as <span class="font-medium">{account.signInName}</span>
                  {account.isAdmin && ' (admin)'}
                </p>
                <form method="post" action={routes.logout.href()}>
                  <CsrfField token={account.csrfToken} />
                  <button type="submit" class={button('ghost', 'block')}>
                    <LogOut size={16} />
                    Log out
                  </button>
                </form>
              </div>
            )}
          </aside>
          <main class="min-h-screen md:ml-56">{handle.props.children}</main>
        </div>
      </Document>
    )
  }
}
