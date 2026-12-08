// Tailwind class sets for the UI primitives, ported from sandbox-dioxus (`ui/src/classes.rs`), which
// took them from sandbox-go-nuxtjs and sandbox-rails-vuejs-inertia. There is no tailwind-merge, so
// callers add only classes that don't conflict with these (pick a variant or size instead).
// Tailwind scans this file, so every class appears here as a full literal.

const BUTTON_BASE =
  'inline-flex shrink-0 items-center rounded-lg border border-transparent bg-clip-padding font-medium whitespace-nowrap transition-all outline-none select-none focus-visible:border-ring focus-visible:ring-3 focus-visible:ring-ring/50 active:translate-y-px disabled:pointer-events-none disabled:opacity-50 [&_svg]:pointer-events-none [&_svg]:shrink-0'

const FIELD =
  'w-full min-w-0 rounded-lg border border-input bg-transparent px-2.5 text-sm font-normal text-foreground transition-colors outline-none placeholder:text-muted-foreground focus-visible:border-ring focus-visible:ring-3 focus-visible:ring-ring/50 aria-invalid:border-destructive aria-invalid:ring-3 aria-invalid:ring-destructive/20'

const CARD = 'flex flex-col overflow-hidden bg-card text-sm text-card-foreground shadow-sm ring-1 ring-foreground/5'

const BUTTON_VARIANTS = {
  default: 'bg-primary text-primary-foreground hover:bg-primary/80',
  outline: 'border-border bg-background hover:bg-muted hover:text-foreground',
  ghost: 'hover:bg-muted hover:text-foreground',
  destructive:
    'bg-destructive/10 text-destructive hover:bg-destructive/20 focus-visible:border-destructive/40 focus-visible:ring-destructive/20',
  destructiveOutline: 'border-border bg-background text-destructive hover:bg-destructive/10',
}

const BUTTON_SIZES = {
  default: 'h-8 justify-center gap-2 px-2.5 text-sm',
  form: 'h-9 justify-center gap-2 px-3 text-xs',
  icon: 'size-8 justify-center',
  /** Full width, left aligned (the sidebar's Log out). */
  block: 'h-8 w-full justify-start gap-2 px-2.5 text-sm',
}

export type ButtonVariant = keyof typeof BUTTON_VARIANTS
export type ButtonSize = keyof typeof BUTTON_SIZES

export function button(variant: ButtonVariant = 'default', size: ButtonSize = 'default'): string {
  return join(BUTTON_BASE, BUTTON_VARIANTS[variant], BUTTON_SIZES[size])
}

export function field(extra = ''): string {
  return join(FIELD, extra)
}

export function card(extra = ''): string {
  return join(CARD, extra)
}

function join(...classes: string[]): string {
  return classes.filter((value) => value !== '').join(' ')
}
