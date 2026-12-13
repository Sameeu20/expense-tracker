import type { Category, CategoryKind } from "@expense-tracker/api-client";
import { groupCategories } from "@/lib/categories";

interface Props {
  categories: Category[];
  name: string;
  id?: string;
  defaultValue?: string;
  value?: string;
  onChange?: (value: string) => void;
  /** Only show categories of these kinds. */
  kinds?: CategoryKind[];
  emptyLabel?: string;
  required?: boolean;
}

/** A category picker grouped by parent; a parent itself can be chosen too. */
export function CategorySelect({ categories, name, id, defaultValue, value, onChange, kinds, emptyLabel, required }: Props) {
  const groups = groupCategories(categories).filter((g) => !kinds || kinds.includes(g.parent.kind));
  return (
    <select
      id={id ?? name}
      name={name}
      defaultValue={value === undefined ? defaultValue : undefined}
      value={value}
      onChange={onChange ? (e) => onChange(e.target.value) : undefined}
      required={required}
    >
      {emptyLabel !== undefined && <option value="">{emptyLabel}</option>}
      {groups.map(({ parent, children }) =>
        children.length === 0 ? (
          <option key={parent.id} value={parent.id}>{parent.name}</option>
        ) : (
          <optgroup key={parent.id} label={parent.name}>
            <option value={parent.id}>{parent.name} (general)</option>
            {children.map((child) => <option key={child.id} value={child.id}>{child.name}</option>)}
          </optgroup>
        ),
      )}
    </select>
  );
}
