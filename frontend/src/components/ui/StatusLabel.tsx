export function StatusLabel({ active }: { active: boolean }) {
  return (
    <span className={`inline-flex items-center gap-1.5 rounded-full px-2.5 py-1 text-xs font-semibold ${
      active ? 'bg-teal-50 text-teal-800' : 'bg-slate-100 text-slate-700'
    }`}>
      <span aria-hidden="true" className="size-1.5 rounded-full bg-current" />
      {active ? 'Activo' : 'Inactivo'}
    </span>
  )
}
