import { Compass } from 'lucide-react'
import { Link, useLocation, useNavigate } from 'react-router'
import { Card } from '@/components/ui/card'
import { Button } from '@/components/ui/button'
import { buttonVariants } from '@/components/ui/button-variants'

/** 404 for any unknown address inside the app (a mistyped link, an old bookmark). */
export function NotFoundPage() {
  const { pathname } = useLocation()
  const navigate = useNavigate()

  return (
    <Card className="flex flex-col items-center gap-4 px-6 py-12 text-center">
      <span className="flex size-16 items-center justify-center rounded-full bg-primary-soft text-primary">
        <Compass className="size-8" aria-hidden />
      </span>
      <p className="bg-gradient-to-r from-primary to-[#8b84ff] bg-clip-text text-6xl font-extrabold text-transparent">
        404
      </p>
      <h1 className="text-2xl font-bold">Страница не найдена</h1>
      <p className="max-w-md text-muted-foreground">
        Адреса <code className="rounded bg-surface-muted px-1.5 py-0.5 break-all text-foreground">{pathname}</code> в
        FLOW нет. Возможно, ссылка устарела или в ней опечатка.
      </p>
      <div className="flex flex-wrap justify-center gap-2">
        <Link to="/" className={buttonVariants()}>
          На главную
        </Link>
        <Button variant="outline" onClick={() => navigate(-1)}>
          Назад
        </Button>
      </div>
    </Card>
  )
}
