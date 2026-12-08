import type { Handle, RemixNode } from 'remix/component'

// The few lucide icons the UI uses, inlined as SVG (https://lucide.dev, ISC license). Ported from
// sandbox-dioxus (`ui/src/components/icons.rs`).

export interface IconProps {
  size: number
  strokeWidth?: number
  class?: string
}

function svg(props: IconProps, children: RemixNode) {
  return (
    <svg
      xmlns="http://www.w3.org/2000/svg"
      width={props.size}
      height={props.size}
      viewBox="0 0 24 24"
      fill="none"
      stroke="currentColor"
      stroke-width={props.strokeWidth ?? 2}
      stroke-linecap="round"
      stroke-linejoin="round"
      class={props.class}
      aria-hidden="true"
    >
      {children}
    </svg>
  )
}

export function ArrowLeft(handle: Handle<IconProps>) {
  return () =>
    svg(
      handle.props,
      <>
        <path d="m12 19-7-7 7-7" />
        <path d="M19 12H5" />
      </>,
    )
}

export function Check(handle: Handle<IconProps>) {
  return () => svg(handle.props, <path d="M20 6 9 17l-5-5" />)
}

export function ChevronDown(handle: Handle<IconProps>) {
  return () => svg(handle.props, <path d="m6 9 6 6 6-6" />)
}

export function CircleAlert(handle: Handle<IconProps>) {
  return () =>
    svg(
      handle.props,
      <>
        <circle cx="12" cy="12" r="10" />
        <line x1="12" x2="12" y1="8" y2="12" />
        <line x1="12" x2="12.01" y1="16" y2="16" />
      </>,
    )
}

export function ListTodo(handle: Handle<IconProps>) {
  return () =>
    svg(
      handle.props,
      <>
        <rect x="3" y="5" width="6" height="6" rx="1" />
        <path d="m3 17 2 2 4-4" />
        <path d="M13 6h8" />
        <path d="M13 12h8" />
        <path d="M13 18h8" />
      </>,
    )
}

export function LogOut(handle: Handle<IconProps>) {
  return () =>
    svg(
      handle.props,
      <>
        <path d="m16 17 5-5-5-5" />
        <path d="M21 12H9" />
        <path d="M9 21H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h4" />
      </>,
    )
}

export function Plus(handle: Handle<IconProps>) {
  return () =>
    svg(
      handle.props,
      <>
        <path d="M5 12h14" />
        <path d="M12 5v14" />
      </>,
    )
}

export function Trash(handle: Handle<IconProps>) {
  return () =>
    svg(
      handle.props,
      <>
        <path d="M19 6v14a2 2 0 0 1-2 2H7a2 2 0 0 1-2-2V6" />
        <path d="M3 6h18" />
        <path d="M8 6V4a2 2 0 0 1 2-2h4a2 2 0 0 1 2 2v2" />
      </>,
    )
}
