"use client";

import { toOptions } from "@/lib/options";
import { useMemo, useState } from "react";
import { ChevronLeft, ChevronRight, RotateCw } from "lucide-react";
import { EmptyState } from "@/components/ui/empty-state";
import { Skeleton } from "@/components/ui/skeleton";
import { ActiveFilters, type ActiveFilter } from "@/components/data-table/active-filters";
import { PAGE_SIZES } from "@/components/data-table/data-table";
import { DateRangePicker } from "@/components/data-table/date-range-picker";
import { FilterPill } from "@/components/data-table/filter-pill";
import { SearchField } from "@/components/data-table/search-field";
import { useTableQuery } from "@/components/data-table/use-table-query";
import { Page, PageHead, Panel, Toolbar } from "@/components/layout/page";
import { useAsync } from "@/hooks/use-async";
import { describeRange, NO_RANGE } from "@/lib/date-range";
import { getErrorMessage } from "@/lib/errors";
import { ExportMenu } from "@/components/export-menu";
import { RequirePermission } from "@/features/access/components/require-permission";
import { usePermissions } from "@/features/access/hooks/use-permissions";
import { PERMISSIONS } from "@/features/access/lib/permissions";
import { useAuthStore } from "@/features/auth/store/auth.store";
import { AuditActivityList } from "@/features/audit/components/audit-activity-list";
import { groupAuditLog } from "@/features/audit/lib/audit-grouping";
import { ACTION_LABELS, TARGET_TYPE_LABELS, actionLabel, targetTypeLabel } from "@/features/audit/lib/audit-labels";
import { auditService } from "@/features/audit/services/audit.service";

const ACTION_OPTIONS = toOptions(ACTION_LABELS);
const TARGET_OPTIONS = toOptions(TARGET_TYPE_LABELS);

function AuditContent() {
  const { can } = usePermissions();
  const isGlobal = useAuthStore((state) => state.user?.country === null);
  const [tab, setTab] = useState<"STAFF" | "DRIVER">("STAFF");
  const query = useTableQuery({ sorting: [{ id: "createdAt", desc: true }] });
  const { filters, range } = query;
  const searchFilters = tab === "STAFF" ? { actor: query.q } : { actor: "", driverQuery: query.q };
  const list = useAsync(
    () => auditService.search({ action: filters.action ?? "", targetType: filters.targetType ?? "", from: range.from, to: range.to, actorType: tab, ...searchFilters }, query.page, query.size, query.sort),
    [tab, filters.action, filters.targetType, query.q, range.from, range.to, query.page, query.size, query.sort],
  );

  const groups = useMemo(() => groupAuditLog(list.data?.items ?? []), [list.data]);
  const total = list.data?.total ?? 0;
  const pageCount = Math.max(1, Math.ceil(total / query.size));

  const changeTab = (next: "STAFF" | "DRIVER") => { setTab(next); query.setSearch(""); query.setPage(0); };

  const active: ActiveFilter[] = [
    ...(filters.action ? [{ key: "action", label: actionLabel(filters.action), onRemove: () => query.setFilter("action", "") }] : []),
    ...(filters.targetType ? [{ key: "target", label: targetTypeLabel(filters.targetType), onRemove: () => query.setFilter("targetType", "") }] : []),
    ...(query.search ? [{ key: "q", label: `${tab === "STAFF" ? "Acteur" : "Chauffeur"} : ${query.search}`, onRemove: () => query.setSearch("") }] : []),
    ...(query.rangeChanged ? [{ key: "range", label: describeRange(range), onRemove: () => query.setRange(NO_RANGE) }] : []),
  ];

  return (
    <Page>
      <PageHead title="Journal d'audit" description="Qui a fait quoi, et quand. Les enregistrements ne peuvent ni être modifiés ni supprimés."
        actions={can(PERMISSIONS.AUDIT_EXPORT) && (
          <ExportMenu range={range} path={(format, c) => auditService.exportPath({ action: filters.action ?? "", targetType: filters.targetType ?? "", from: c.range.from, to: c.range.to, actorType: tab, ...searchFilters }, format)}
            filename="audit" failure="Impossible d'exporter le journal d'audit." />
        )} />
      <Panel>
        <div className="flex gap-1 border-b border-line px-4 pt-3">
          {(["STAFF", "DRIVER"] as const).map((value) => (
            <button key={value} type="button" onClick={() => changeTab(value)}
              className={`rounded-t-md px-3 py-2 text-sm font-medium ${tab === value ? "border-b-2 border-primary text-ink" : "text-muted hover:text-ink"}`}>
              {value === "STAFF" ? "Équipe" : "Chauffeurs"}
            </button>
          ))}
        </div>
        <Toolbar start={(
          <>
            <SearchField label={tab === "STAFF" ? "Rechercher un acteur" : "Rechercher un chauffeur"}
              placeholder={tab === "STAFF" ? "Rechercher un acteur (email)" : "Nom, téléphone, e-mail ou véhicule (ex. V-020)"} value={query.search} onChange={query.setSearch} />
            <FilterPill label="Action" value={filters.action ?? ""} options={ACTION_OPTIONS} onChange={(value) => query.setFilter("action", value)} />
            <FilterPill label="Cible" value={filters.targetType ?? ""} options={TARGET_OPTIONS} onChange={(value) => query.setFilter("targetType", value)} />
            <DateRangePicker value={range} onChange={query.setRange} />
          </>
        )} />
        <ActiveFilters filters={active} onClear={query.reset} />
        {list.error ? (
          <div className="flex flex-col items-center gap-3 px-6 py-14 text-center">
            <p className="text-sm font-medium text-ink">Le journal n&apos;a pas pu être chargé.</p>
            <p className="max-w-sm text-sm text-muted">{getErrorMessage(list.error, "Vérifiez votre connexion puis réessayez.")}</p>
            <button type="button" onClick={list.reload} className="inline-flex items-center gap-2 rounded-md border border-line px-3 py-1.5 text-sm font-medium hover:bg-slate-50"><RotateCw className="h-4 w-4" /> Réessayer</button>
          </div>
        ) : list.data === null ? (
          <div className="space-y-2 p-4">{Array.from({ length: 6 }, (_, i) => <Skeleton key={i} className="h-10 w-full" />)}</div>
        ) : groups.length === 0 ? (
          <EmptyState title="Aucun enregistrement" description="Aucune action ne correspond à ces filtres. Élargissez la période ou effacez un filtre." />
        ) : (
          <AuditActivityList groups={groups} isGlobal={isGlobal} />
        )}
        <div className="flex flex-wrap items-center justify-between gap-3 border-t border-line px-4 py-2.5 text-sm text-muted">
          <span className="tabular-nums">{total === 0 ? "Aucun résultat" : `${query.page * query.size + 1}–${Math.min(total, (query.page + 1) * query.size)} sur ${total}`}</span>
          <div className="flex items-center gap-3">
            <label className="flex items-center gap-2 text-xs">
              Lignes par page
              <select value={query.size} onChange={(e) => query.setSize(Number(e.target.value))} className="h-8 rounded-md border border-line bg-white px-2 text-sm text-ink focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-primary">
                {PAGE_SIZES.map((size) => <option key={size} value={size}>{size}</option>)}
              </select>
            </label>
            <div className="flex items-center gap-1">
              <button type="button" aria-label="Page précédente" disabled={query.page === 0} onClick={() => query.setPage(query.page - 1)} className="inline-flex h-8 w-8 items-center justify-center rounded-md border border-line text-ink hover:bg-slate-50 disabled:cursor-not-allowed disabled:opacity-40"><ChevronLeft className="h-4 w-4" /></button>
              <span className="min-w-[4.5rem] text-center text-xs tabular-nums">Page {query.page + 1} / {pageCount}</span>
              <button type="button" aria-label="Page suivante" disabled={query.page + 1 >= pageCount} onClick={() => query.setPage(query.page + 1)} className="inline-flex h-8 w-8 items-center justify-center rounded-md border border-line text-ink hover:bg-slate-50 disabled:cursor-not-allowed disabled:opacity-40"><ChevronRight className="h-4 w-4" /></button>
            </div>
          </div>
        </div>
      </Panel>
    </Page>
  );
}

export function AuditPage() {
  return (
    <RequirePermission permission={PERMISSIONS.AUDIT_READ}>
      <AuditContent />
    </RequirePermission>
  );
}
