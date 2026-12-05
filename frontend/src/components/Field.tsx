import type { InputHTMLAttributes, ReactNode, SelectHTMLAttributes } from 'react'

/** Look of every input, without a width: the width is chosen by the caller. */
const INPUT_BASE =
  'rounded-md border border-zinc-200 bg-white px-2.5 py-1.5 text-sm shadow-xs outline-none focus:border-indigo-500 focus:ring-2 focus:ring-indigo-500/20 disabled:opacity-60 dark:border-zinc-700 dark:bg-zinc-950'

/** Full-width input, as used in forms. */
export const INPUT_CLASS = `${INPUT_BASE} w-full`

interface FieldProps {
  label: string
  hint?: string
  children: ReactNode
}

/** Label, control and optional hint, stacked. */
export function Field({ label, hint, children }: FieldProps) {
  return (
    <label className="flex flex-col gap-1 text-sm">
      <span className="font-medium text-zinc-700 dark:text-zinc-300">{label}</span>
      {children}
      {hint && <span className="text-xs text-zinc-500 dark:text-zinc-400">{hint}</span>}
    </label>
  )
}

// `className` replaces the default full width, so a caller can make a control compact
// (two width classes in one list would conflict, and Tailwind does not let the last one win).

export function TextInput({ className = 'w-full', ...props }: InputHTMLAttributes<HTMLInputElement>) {
  return <input {...props} className={`${INPUT_BASE} ${className}`} />
}

interface SelectOption {
  value: string
  label: string
}

interface SelectProps extends Omit<SelectHTMLAttributes<HTMLSelectElement>, 'onChange'> {
  options: SelectOption[]
  /** Label of the empty choice; omit it to force a value. */
  placeholder?: string
  onValueChange: (value: string) => void
}

export function Select({ options, placeholder, onValueChange, className = 'w-full', ...props }: SelectProps) {
  return (
    <select {...props} onChange={(event) => onValueChange(event.target.value)} className={`${INPUT_BASE} ${className}`}>
      {placeholder !== undefined && <option value="">{placeholder}</option>}
      {options.map((option) => (
        <option key={option.value} value={option.value}>
          {option.label}
        </option>
      ))}
    </select>
  )
}
