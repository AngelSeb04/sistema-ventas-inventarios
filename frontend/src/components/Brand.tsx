import { Boxes } from 'lucide-react'

export function Brand({ inverse = false }: { inverse?: boolean }) {
  return (
    <div className={`flex items-center gap-3 ${inverse ? 'text-white' : 'text-ink'}`}>
      <span className="grid size-10 shrink-0 place-items-center rounded-[0.8rem] bg-accent text-white shadow-sm">
        <Boxes size={23} strokeWidth={1.7} aria-hidden="true" />
      </span>
      <span className="text-[0.96rem] font-bold tracking-tight">Ventas e Inventarios</span>
    </div>
  )
}
