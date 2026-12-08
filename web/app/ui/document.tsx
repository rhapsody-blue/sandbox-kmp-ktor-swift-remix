import type { Handle, RemixNode } from 'remix/component'

import { stylesheetHref } from '../assets.ts'

export interface DocumentProps {
  children?: RemixNode
  /** The page's name; the tab shows "<title> | Task Manager", or "Task Manager" without one. */
  title?: string
}

export const APP_NAME = 'Task Manager'

// No browser runtime: pages are plain server-rendered HTML and forms do full page loads. With the
// Remix runtime (`run()` in a browser entry), form posts become in-place frame navigations and an
// open <dialog> survives the update (Phase 0 finding), so add one only together with a
// `clientEntry` that needs it.
export function Document(handle: Handle<DocumentProps>) {
  return () => {
    const { children, title } = handle.props

    return (
      <html lang="en">
        <head>
          <meta charSet="utf-8" />
          <meta name="viewport" content="width=device-width, initial-scale=1" />
          <link rel="icon" type="image/svg+xml" href="/favicon.svg" />
          <title>{title ? `${title} | ${APP_NAME}` : APP_NAME}</title>
          <link rel="stylesheet" href={stylesheetHref} />
        </head>
        <body>{children}</body>
      </html>
    )
  }
}
