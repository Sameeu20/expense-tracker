import type { Metadata } from "next";
import { AddCategoryForm, AddRuleForm, ApplyRulesButton, CategoryRow, RuleList } from "@/components/category-forms";
import { api } from "@/lib/api";
import { groupCategories, KIND_LABELS } from "@/lib/categories";
import { requireUser } from "@/lib/current-user";

export const metadata: Metadata = { title: "Categories · Expense Tracker" };

export default async function CategoriesPage({ searchParams }: { searchParams: Promise<{ archived?: string }> }) {
  const { accessToken } = await requireUser("/categories");
  const { archived } = await searchParams;
  const showArchived = archived === "1";
  const client = api(accessToken);
  const [categories, rules] = await Promise.all([client.categories.list(), client.rules.list()]);
  const groups = groupCategories(categories, { includeArchived: showArchived });

  return (
    <>
      <h1>Categories</h1>

      <section className="card">
        <h2>Merchant rules</h2>
        <p className="muted">
          Rules pick a category automatically when you leave it on “Auto”, and later for imported statements.
        </p>
        <RuleList rules={rules} categories={categories} />
        <AddRuleForm categories={categories} />
        <ApplyRulesButton />
      </section>

      <section className="card">
        <h2>Add a category</h2>
        <AddCategoryForm categories={categories} />
      </section>

      {(["EXPENSE", "INCOME", "TRANSFER"] as const).map((kind) => (
        <section key={kind} className="card">
          <h2>{KIND_LABELS[kind]}</h2>
          {groups.filter((g) => g.parent.kind === kind).map(({ parent, children }) => (
            <div key={parent.id} className="category-group">
              <CategoryRow category={parent} categories={categories} />
              <div className="category-children">
                {children.map((child) => <CategoryRow key={child.id} category={child} categories={categories} />)}
              </div>
            </div>
          ))}
        </section>
      ))}

      <p>
        <a href={showArchived ? "/categories" : "/categories?archived=1"}>
          {showArchived ? "Hide archived categories" : "Show archived categories"}
        </a>
      </p>
    </>
  );
}
