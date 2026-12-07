import { SelectField } from '../../components/ui/SelectField'

export function SortSelect({ fields, selected, change }: {
  fields: Record<string, string>
  selected: string
  change: (sort: string) => void
}) {
  return (
    <SelectField label="Ordenar por" value={selected} onChange={event => change(event.target.value)}>
      {Object.entries(fields).flatMap(([key, label]) => [
        <option key={`${key},asc`} value={`${key},asc`}>{label} · Ascendente</option>,
        <option key={`${key},desc`} value={`${key},desc`}>{label} · Descendente</option>,
      ])}
    </SelectField>
  )
}
