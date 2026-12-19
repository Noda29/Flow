import { Compass } from 'lucide-react'
import { Link, useLocation, useNavigate } from 'react-router'
import { Card } from '@/components/ui/card'
import { Button } from '@/components/ui/button'
import { buttonVariants } from '@/components/ui/button-variants'
import { useI18n } from '@/i18n/use-i18n'

/** 404 for any unknown address inside the app (a mistyped link, an old bookmark). */
export function NotFoundPage() {
  const { pathname } = useLocation()
  const navigate = useNavigate()
  const { t } = useI18n()

  return (
    <Card className="flex flex-col items-center gap-4 px-6 py-12 text-center">
      <span className="flex size-16 items-center justify-center rounded-full bg-primary-soft text-primary">
        <Compass className="size-8" aria-hidden />
      </span>
      <p className="bg-gradient-to-r from-primary to-[#8b84ff] bg-clip-text text-6xl font-extrabold text-transparent">
        404
      </p>
      <h1 className="text-2xl font-bold">{t('notFound.title')}</h1>
      <p className="max-w-md text-muted-foreground">
        {t('notFound.before')}{' '}
        <code className="rounded bg-surface-muted px-1.5 py-0.5 break-all text-foreground">{pathname}</code>{' '}
        {t('notFound.after')}
      </p>
      <div className="flex flex-wrap justify-center gap-2">
        <Link to="/" className={buttonVariants()}>
          {t('notFound.home')}
        </Link>
        <Button variant="outline" onClick={() => navigate(-1)}>
          {t('action.back')}
        </Button>
      </div>
    </Card>
  )
}
