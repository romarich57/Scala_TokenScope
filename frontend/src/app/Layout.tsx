import { NavLink, Outlet } from 'react-router'
import { FolderKanban, LayoutDashboard, ListOrdered, LogOut, Moon, Settings, Sun, Telescope } from 'lucide-react'
import { useSession, useSignOut } from '../features/auth/useSession'
import { useTheme } from './useTheme'

const NAVIGATION = [
  { to: '/', label: 'Dashboard', icon: LayoutDashboard },
  { to: '/requests', label: 'Requests', icon: ListOrdered },
  { to: '/projects', label: 'Projects', icon: FolderKanban },
  { to: '/settings', label: 'Settings', icon: Settings },
]

/** Side navigation and page area (PRD §7.2). */
export function Layout() {
  const { theme, toggle } = useTheme()
  const { data: user } = useSession()
  const signOut = useSignOut()

  return (
    <div className="flex min-h-screen">
      <aside className="sticky top-0 flex h-screen w-56 shrink-0 flex-col border-r border-zinc-200 bg-white px-3 py-4 dark:border-zinc-800 dark:bg-zinc-900">
        <div className="mb-6 flex items-center gap-2 px-2">
          <span className="flex size-7 items-center justify-center rounded-md bg-indigo-600 text-white">
            <Telescope className="size-4" />
          </span>
          <span className="font-semibold tracking-tight">TokenScope</span>
        </div>

        <nav className="flex flex-1 flex-col gap-0.5">
          {NAVIGATION.map(({ to, label, icon: Icon }) => (
            <NavLink
              key={to}
              to={to}
              end={to === '/'}
              className={({ isActive }) =>
                `flex items-center gap-2.5 rounded-md px-2 py-1.5 text-sm transition-colors ${
                  isActive
                    ? 'bg-zinc-100 font-medium text-zinc-900 dark:bg-zinc-800 dark:text-zinc-100'
                    : 'text-zinc-600 hover:bg-zinc-50 hover:text-zinc-900 dark:text-zinc-400 dark:hover:bg-zinc-800/60 dark:hover:text-zinc-100'
                }`
              }
            >
              <Icon className="size-4" />
              {label}
            </NavLink>
          ))}
        </nav>

        <button
          type="button"
          onClick={toggle}
          className="flex items-center gap-2.5 rounded-md px-2 py-1.5 text-sm text-zinc-600 hover:bg-zinc-50 dark:text-zinc-400 dark:hover:bg-zinc-800/60"
        >
          {theme === 'dark' ? <Sun className="size-4" /> : <Moon className="size-4" />}
          {theme === 'dark' ? 'Light mode' : 'Dark mode'}
        </button>

        <div className="mt-2 border-t border-zinc-200 pt-2 dark:border-zinc-800">
          <p className="truncate px-2 py-1 text-xs text-zinc-500 dark:text-zinc-400" title={user?.username}>
            {user?.username}
          </p>
          <button
            type="button"
            onClick={() => signOut.mutate()}
            disabled={signOut.isPending}
            className="flex w-full items-center gap-2.5 rounded-md px-2 py-1.5 text-sm text-zinc-600 hover:bg-zinc-50 disabled:opacity-60 dark:text-zinc-400 dark:hover:bg-zinc-800/60"
          >
            <LogOut className="size-4" />
            Sign out
          </button>
        </div>
      </aside>

      <main className="min-w-0 flex-1 px-8 py-6">
        <div className="mx-auto max-w-7xl">
          <Outlet />
        </div>
      </main>
    </div>
  )
}
