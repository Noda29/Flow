import { ArrowRight, Eye, EyeOff, Headset, LockKeyhole, Mail } from 'lucide-react'
import { useState, type FormEvent } from 'react'
import { Navigate, useLocation, useNavigate } from 'react-router'
import { useLogin } from '@/api/generated/auth/auth'
import { problemMessage } from '@/api/http'
import { useAuth } from '@/auth/use-auth'
import { Logo } from '@/components/layout/logo'
import { Button } from '@/components/ui/button'
import { Input } from '@/components/ui/input'
import { Mascot } from '@/components/mascot'
import { useI18n } from '@/i18n/use-i18n'
import { LanguageSwitcher } from '@/i18n/language-switcher'

/** docs/design/login.jpg — «С возвращением!» */
export function LoginPage() {
  const { token, signIn } = useAuth()
  const navigate = useNavigate()
  const location = useLocation()
  const { t } = useI18n()
  const from = (location.state as { from?: string } | null)?.from ?? '/'

  const [email, setEmail] = useState('')
  const [password, setPassword] = useState('')
  const [remember, setRemember] = useState(true)
  const [showPassword, setShowPassword] = useState(false)

  const login = useLogin({
    mutation: {
      onSuccess: (res) => {
        if (!res.accessToken) return
        signIn(res.accessToken, remember)
        navigate(from, { replace: true })
      },
    },
  })

  if (token) return <Navigate to={from} replace />

  const onSubmit = (e: FormEvent) => {
    e.preventDefault()
    login.mutate({ data: { email: email.trim(), password, rememberMe: remember } })
  }

  const error =
    login.isError &&
    ((login.error.response?.status === 401 && t('login.wrong')) || problemMessage(login.error, t('login.failed')))

  return (
    <div className="relative grid min-h-dvh place-items-center px-4 py-10">
      <div className="pointer-events-none absolute bottom-6 left-6 hidden items-end gap-2 xl:flex">
        <Mascot className="w-52" />
        <div className="mb-40 -ml-6 rounded-card bg-surface px-4 py-3 text-sm shadow-card">
          <p className="font-semibold text-primary">{t('login.hello')}</p>
          <p className="text-muted-foreground">
            {t('login.helloText1')}
            <br />
            {t('login.helloText2')}
          </p>
        </div>
      </div>

      <main className="w-full max-w-md rounded-card bg-surface/85 p-6 shadow-card backdrop-blur sm:p-8">
        <div className="flex items-start justify-between gap-3">
          <Logo />
          <LanguageSwitcher />
        </div>
        <h1 className="mt-6 text-3xl font-extrabold tracking-tight sm:text-4xl">{t('login.title')}</h1>
        <p className="mt-3 text-muted-foreground">
          {t('login.subtitle')}
        </p>

        <form className="mt-6 flex flex-col gap-4" onSubmit={onSubmit} noValidate>
          <Input
            icon={<Mail className="size-5" />}
            type="email"
            name="email"
            autoComplete="username"
            placeholder={t('login.emailHint')}
            aria-label={t('login.email')}
            required
            value={email}
            onChange={(e) => setEmail(e.target.value)}
          />
          <Input
            icon={<LockKeyhole className="size-5" />}
            type={showPassword ? 'text' : 'password'}
            name="password"
            autoComplete="current-password"
            placeholder={t('login.password')}
            aria-label={t('login.password')}
            required
            value={password}
            onChange={(e) => setPassword(e.target.value)}
            trailing={
              <button
                type="button"
                className="text-primary"
                aria-label={showPassword ? t('login.hidePassword') : t('login.showPassword')}
                onClick={() => setShowPassword((v) => !v)}
              >
                {showPassword ? <EyeOff className="size-5" /> : <Eye className="size-5" />}
              </button>
            }
          />

          <div className="flex flex-wrap items-center justify-between gap-2 text-sm">
            <label className="flex cursor-pointer items-center gap-2">
              <input
                type="checkbox"
                className="size-5 accent-primary"
                checked={remember}
                onChange={(e) => setRemember(e.target.checked)}
              />
              {t('login.remember')}
            </label>
            <span className="text-primary" title={t('login.forgotHint')}>
              {t('login.forgot')}
            </span>
          </div>

          {error && (
            <p role="alert" className="rounded-control bg-danger-soft px-4 py-2 text-sm text-danger">
              {error}
            </p>
          )}

          <Button type="submit" size="lg" className="mt-2" disabled={login.isPending || !email || !password}>
            {login.isPending ? t('login.signingIn') : t('login.submit')}
            <ArrowRight className="size-5" />
          </Button>
        </form>

        <div className="mt-6 flex items-start gap-3 text-sm">
          <Headset className="mt-0.5 size-6 shrink-0 text-primary" aria-hidden />
          <p>
            <span className="font-semibold">{t('login.trouble')}</span>
            <br />
            <span className="text-muted-foreground">{t('login.troubleHint')}</span>
          </p>
        </div>
      </main>
    </div>
  )
}
