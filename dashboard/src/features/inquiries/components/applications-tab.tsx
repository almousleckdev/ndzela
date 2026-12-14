"use client";

import { useState } from "react";
import { EmptyState } from "@/components/ui/empty-state";
import { BulkDelete } from "@/components/data-table/bulk-delete";
import { DataTable } from "@/components/data-table/data-table";
import { DateRangePicker } from "@/components/data-table/date-range-picker";
import { usePermissions } from "@/features/access/hooks/use-permissions";
import { PERMISSIONS } from "@/features/access/lib/permissions";
import { SearchField } from "@/components/data-table/search-field";
import { useTableQuery } from "@/components/data-table/use-table-query";
import { Toolbar } from "@/components/layout/page";
import { useAsync } from "@/hooks/use-async";
import { ApplicationDialog } from "@/features/inquiries/components/application-dialog";
import { applicationColumns } from "@/features/inquiries/components/application-columns";
import { StatusTabs } from "@/features/inquiries/components/status-tabs";
import { useResendDecision } from "@/features/inquiries/components/use-resend";
import { APPLICATION_ROW_MARKER, APPLICATION_ROW_TONE } from "@/features/inquiries/lib/labels";
import { inquiriesService } from "@/features/inquiries/services/inquiries.service";
import type { Application, ApplicationStatus } from "@/features/inquiries/types";

// The driver applications received from the website, newest first.
export function ApplicationsTab({ onChanged }: { onChanged: () => void }) {
  const query = useTableQuery({ filters: { status: "NEW" } });
  const status = (query.filters.status || "NEW") as ApplicationStatus;
  const { range } = query;
  const list = useAsync(() => inquiriesService.applications(status, query.q, range.from, range.to, query.page, query.size), [status, query.q, range.from, range.to, query.page, query.size]);
  const [opened, setOpened] = useState<Application | null>(null);
  const { can } = usePermissions();
  const [selected, setSelected] = useState<Set<string>>(new Set());

  const counts = useAsync(() => inquiriesService.applicationCounts(), []);
  const refresh = () => { list.reload(); counts.reload(); onChanged(); };
  const { sending, resend } = useResendDecision(refresh);
  const manage = can(PERMISSIONS.INQUIRIES_MANAGE);
  const columns = applicationColumns({ onOpen: setOpened, onResend: manage ? resend : undefined, sending });

  return (
    <>
      <StatusTabs value={status} counts={counts.data ?? null} onChange={(next) => { query.setFilter("status", next); setSelected(new Set()); }} />
      <Toolbar start={(
          <SearchField label="Rechercher une candidature" placeholder="Nom, e-mail ou téléphone" value={query.search} onChange={query.setSearch} />
      )} end={<DateRangePicker value={range} onChange={query.setRange} />} />
      {can(PERMISSIONS.INQUIRIES_MANAGE) && (
        <BulkDelete items={list.data?.items ?? []} selected={selected} onSelectedChange={setSelected} idOf={(a) => a.id} nameOf={(a) => `${a.firstName} ${a.lastName}`}
          remove={(a) => inquiriesService.deleteApplication(a.id)} noun={{ one: "candidature", many: "candidatures" }} note="La suppression est définitive." onDone={refresh} />
      )}
      <DataTable columns={columns} data={list.data?.items ?? null} error={list.error} onRetry={list.reload} getRowId={(row) => row.id} rowMarker={(row) => APPLICATION_ROW_MARKER[row.status]} rowTone={(row) => APPLICATION_ROW_TONE[row.status]} selection={can(PERMISSIONS.INQUIRIES_MANAGE) ? { selected, onChange: setSelected } : undefined}
        server={{ total: list.data?.total ?? 0, page: query.page, size: query.size, onPageChange: query.setPage, onSizeChange: query.setSize, sorting: [], onSortingChange: () => {} }}
        empty={<EmptyState title="Aucune candidature" description="Les candidatures envoyées depuis le site apparaissent ici." />} />
      {opened && (
        <ApplicationDialog application={opened} onClose={() => setOpened(null)}
          onSaved={() => { setOpened(null); refresh(); }}
          onDeleted={() => { setOpened(null); refresh(); }} />
      )}
    </>
  );
}
