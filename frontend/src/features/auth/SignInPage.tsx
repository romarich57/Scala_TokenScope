import { useState, type FormEvent } from 'react'
import { Telescope } from 'lucide-react'
import { Button } from '../../components/Button'
import { Field, TextInput } from '../../components/Field'
import { InlineError } from '../../components/States'
import { describeError } from '../../data/apiError'
import { useSignIn } from './useSession'

/** Sign-in and account creation: a username and a password, nothing more. */
export function SignInPage() {
  const [createAccount, setCreateAccount] = useState(false)
  const [username, setUsername] = useState('')
  const [password, setPassword] = useState('')
  const signIn = useSignIn()

  const submit = (event: FormEvent) => {
    event.preventDefault()
    signIn.mutate({ credentials: { username, password }, createAccount })
  }

  const switchMode = () => {
    setCreateAccount(!createAccount)
    signIn.reset()
  }

  return (
    <div className="flex min-h-screen items-center justify-center px-4">
      <div className="w-full max-w-sm rounded-lg border border-zinc-200 bg-white p-6 dark:border-zinc-800 dark:bg-zinc-900">
        <div className="mb-6 flex items-center gap-2">
          <span className="flex size-7 items-center justify-center rounded-md bg-indigo-600 text-white">
            <Telescope className="size-4" />
          </span>
          <span className="font-semibold tracking-tight">TokenScope</span>
        </div>
        <h1 className="mb-4 text-lg font-semibold">{createAccount ? 'Create an account' : 'Sign in'}</h1>

        <form onSubmit={submit} className="flex flex-col gap-4">
          <Field label="Username">
            <TextInput
              value={username}
              onChange={(event) => setUsername(event.target.value)}
              autoComplete="username"
              maxLength={100}
              required
              autoFocus
            />
          </Field>
          <Field label="Password">
            <TextInput
              type="password"
              value={password}
              onChange={(event) => setPassword(event.target.value)}
              autoComplete={createAccount ? 'new-password' : 'current-password'}
              maxLength={255}
              required
            />
          </Field>
          {signIn.isError && <InlineError problem={describeError(signIn.error)} />}
          <Button type="submit" variant="primary" disabled={signIn.isPending}>
            {createAccount ? 'Create account' : 'Sign in'}
          </Button>
        </form>

        <p className="mt-4 text-center text-sm text-zinc-500 dark:text-zinc-400">
          {createAccount ? 'Already have an account?' : 'No account yet?'}{' '}
          <button type="button" onClick={switchMode} className="font-medium text-indigo-600 hover:underline">
            {createAccount ? 'Sign in' : 'Create one'}
          </button>
        </p>
      </div>
    </div>
  )
}
