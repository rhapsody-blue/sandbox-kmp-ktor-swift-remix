import type { Handle, RemixNode } from 'remix/component'

import { ArrowLeft } from './icons.tsx'

// Page building blocks, ported from sandbox-dioxus (`components/page.rs`).

export interface PageContentProps {
  /** The narrow width for forms and details; the list uses the wide one. */
  narrow?: boolean
  children?: RemixNode
}

export function PageContent(handle: Handle<PageContentProps>) {
  return () => {
    let width = handle.props.narrow ? 'max-w-[870px] px-6' : 'max-w-[1120px] px-6 md:px-[42px]'
    return (
      <section class={`mx-auto w-full pt-10 pb-6 max-md:px-4 max-md:pt-7 ${width}`}>
        {handle.props.children}
      </section>
    )
  }
}

export interface PageHeaderProps {
  title: string
  subtitle: string
}

export function PageHeader(handle: Handle<PageHeaderProps>) {
  return () => (
    <div class="mb-5">
      <div class="mb-2 text-[10px] font-bold tracking-[1.25px] text-muted-foreground">TASK DETAILS</div>
      <h1 class="mb-1.5 text-[28px] font-bold tracking-tight text-foreground max-md:text-2xl">
        {handle.props.title}
      </h1>
      <p class="m-0 text-xs text-muted-foreground">{handle.props.subtitle}</p>
    </div>
  )
}

export interface BackLinkProps {
  href: string
  label: string
}

export function BackLink(handle: Handle<BackLinkProps>) {
  return () => (
    <a
      href={handle.props.href}
      class="mb-6 inline-flex items-center gap-2 text-xs text-muted-foreground hover:text-primary"
    >
      <ArrowLeft size={16} />
      {handle.props.label}
    </a>
  )
}
