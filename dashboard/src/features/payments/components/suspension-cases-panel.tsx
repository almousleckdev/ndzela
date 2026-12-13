"use client";

import { useState } from "react";
import { ConfirmDialog } from "@/components/ui/confirm-dialog";
import { EmptyState } from "@/components/ui/empty-state";
import { DataTable } from "@/components/data-table/data-table";
import { Panel } from "@/components/layout/page";
import { useAsync } from "@/hooks/use-async";
import { useToast } from "@/hooks/use-toast";
import { getErrorMessage } from "@/lib/errors";
import { usePermissions } from "@/features/access/hooks/use-permissions";
import { PERMISSIONS } from "@/features/access/lib/permissions";
import { suspensionCaseColumns } from "@/features/payments/components/suspension-case-columns";
import { paymentsService } from "@/features/payments/services/payments.service";
import type { SuspensionCase } from "@/features/payments/types";

const PAGE_SIZE = 20;

// Attempts to help a suspended driver charge, newest first. For staff only: the other account is shown only as far as the Zella app allows.
export function SuspensionCasesPanel() {
  const { can } = usePermissions();
  const { addToast } = useToast();
  const [page, setPage] = useState(0);
  const [size, setSize] = useState(PAGE_SIZE);
  const [deleting, setDeleting] = useState<SuspensionCase | null>(null);
  const [isDeleting, setIsDeleting] = useState(false);
  const list = useAsync(() => paymentsService.suspensionCases(page, size), [page, size]);

  const confirmDelete = async () => {
    if (!deleting) return;
    setIsDeleting(true);
    try {
      await paymentsService.deleteSuspensionCase(deleting.id);
      addToast({ title: "Succès", description: "Cas supprimé.", type: "success" });
      list.reload();
    } catch (error) {
      addToast({ title: "Erreur", description: getErrorMessage(error, "Impossible de supprimer ce cas."), type: "error" });
    }
    setIsDeleting(false);
    setDeleting(null);
  };

  return (
    <Panel>
      <h2 className="px-4 pt-4 text-base font-semibold text-ink">Aides détectées pendant une suspension</h2>
      <p className="px-4 pb-2 text-sm text-muted">Une recharge payée avec le numéro d&apos;un chauffeur suspendu a été refusée. Les indices sont à vérifier avant toute sanction.</p>
      <DataTable columns={suspensionCaseColumns(can(PERMISSIONS.ARREARS_MANAGE) ? setDeleting : undefined)} data={list.data?.items ?? null} error={list.error} onRetry={list.reload} getRowId={(row) => row.id}
        server={{ total: list.data?.total ?? 0, page, size, onPageChange: setPage, onSizeChange: setSize, sorting: [], onSortingChange: () => undefined }}
        empty={<EmptyState title="Aucune aide détectée" description="Aucun compte n'a servi à aider un chauffeur suspendu." />} />
      <ConfirmDialog isOpen={deleting !== null} onClose={() => setDeleting(null)} onConfirm={confirmDelete} title="Supprimer ce cas ?"
        description="Ce cas disparaîtra de la liste. La tentative refusée côté Zella n'est pas modifiée." confirmText="Supprimer" cancelText="Annuler" destructive isLoading={isDeleting} />
    </Panel>
  );
}
