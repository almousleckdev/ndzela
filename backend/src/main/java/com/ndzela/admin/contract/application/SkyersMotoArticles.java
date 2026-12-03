package com.ndzela.admin.contract.application;

import com.ndzela.admin.common.text.ColorNames;
import com.ndzela.admin.contract.domain.Contract;
import com.ndzela.admin.contract.domain.snapshot.ContractSnapshot;

import java.math.BigDecimal;
import java.util.List;

import static com.ndzela.admin.contract.application.PdfBlocks.fcfa;
import static com.ndzela.admin.contract.application.PdfBlocks.row;

// Mali's moto contract: a caution, daily rent due by 9am via Orange Money, and the 18-unbroken-month
// ownership transfer with its 6-consecutive-unpaid-day rupture reset. Follows "Contract moto.pdf"; every
// data field comes from the snapshot, never the sample document's own names, phone numbers or plate.
final class SkyersMotoArticles {
    private final PdfBlocks b;
    private final Contract contract;
    private final ContractSnapshot s;

    SkyersMotoArticles(PdfBlocks blocks, Contract contract, ContractSnapshot snapshot) {
        this.b = blocks;
        this.contract = contract;
        this.s = snapshot;
    }

    void write() {
        object();
        vehicle();
        caution();
        financial();
        owner();
        usage();
        insurance();
        restitution();
        ownership();
        termination();
        dispute();
    }

    private void object() {
        b.article("ARTICLE 1 : OBJET DU CONTRAT");
        b.para("Le Propriétaire met à disposition du Locataire la moto électrique objet du présent contrat, exclusivement pour l'activité de transport.");
    }

    private void vehicle() {
        var v = s.vehicle();
        b.article("ARTICLE 2 : DÉSIGNATION ET IDENTIFICATION DE LA MOTO");
        b.grid(List.of(row("Caractéristique", "Valeur"), row("Marque", v.brand()), row("Modèle", v.model()), row("N° véhicule", v.fleetNumber()),
                row("Immatriculation", v.plate()), row("Couleur", ColorNames.of(v.color())), row("N° de série (VIN)", v.vin() == null ? "Non renseigné" : v.vin()),
                row("Année", String.valueOf(v.year()))), true);
    }

    private void caution() {
        b.article("ARTICLE 3 : DÉPÔT DE CAUTION FIDUCIAIRE");
        b.grid(List.of(row("Désignation", "Montant"), row("Caution versée", fcfa(contract.getDeposit()))), true);
        b.para("La caution est restituée à la fin du contrat, après déduction des sommes dues au titre des loyers impayés, des réparations nécessaires "
                + "ou du remplacement d'accessoires manquants.");
    }

    private void financial() {
        b.article("ARTICLE 4 : MONTANT ET MODALITÉS DE PAIEMENT DU LOYER");
        b.grid(List.of(row("Désignation", "Valeur"), row("Loyer journalier", fcfa(contract.getDailyRent())), row("Moyen de paiement", "Orange Money"),
                row("Échéance", "Chaque jour avant 9h00 le lendemain")), true);
        b.para("En cas de retard de paiement, les montants dus sont prélevés sur la caution.");
        b.para("La première recharge de la journée est gratuite ; les recharges suivantes sont facturées au Locataire à raison de " + fcfa(new BigDecimal("1000")) + " chacune.");
    }

    private void owner() {
        b.article("ARTICLE 5 : OBLIGATIONS DU PROPRIÉTAIRE");
        b.para("Le Propriétaire s'engage, avant la mise à disposition de la moto, à respecter et à mettre à jour toutes les formalités administratives "
                + "en lien avec elle (vignette, assurance, stationnement) et est responsable de sa maintenance.");
    }

    private void usage() {
        b.article("ARTICLE 6 : CONDITIONS D'UTILISATION DE LA MOTO");
        b.bullet("Utiliser la moto conformément au présent contrat et respecter le Code de la route ;");
        b.bullet("Présenter un certificat de résidence et une pièce d'identité en cours de validité ;");
        b.bullet("Ne pas exercer d'activité illégale ; la moto est à utiliser uniquement dans le district de Bamako et son environnement ;");
        b.bullet("Être la seule personne autorisée à conduire la moto, sauf autorisation écrite préalable du Propriétaire ;");
        b.bullet("Informer immédiatement le Propriétaire de tout problème affèrent à la moto (panne, accident, saisie).");
    }

    private void insurance() {
        b.article("ARTICLE 7 : ASSURANCE ET RESPONSABILITÉ");
        b.para("La moto est couverte par une police d'assurance de responsabilité civile (RC) souscrite par le Propriétaire. "
                + "Le Locataire est responsable des dommages non couverts ou causés par sa négligence.");
        b.para("En cas d'accident, le Locataire informe immédiatement le Propriétaire et fournit le procès-verbal de constat. "
                + "En cas de vol, il dépose plainte auprès des autorités et en fournit une copie au Propriétaire.");
    }

    private void restitution() {
        b.article("ARTICLE 8 : RESTITUTION DE LA MOTO");
        b.para("Le Locataire s'engage à restituer la moto dans le même état qu'il l'a reçue, à l'adresse du Propriétaire, et à s'assurer de sa propreté. "
                + "Une restitution anticipée requiert un préavis de 3 jours.");
    }

    private void ownership() {
        b.article("ARTICLE 9 : TRANSFERT DE PROPRIÉTÉ");
        b.para("9.1. Dans le cadre d'une location ininterrompue d'une durée de dix-huit (18) mois consécutifs, la moto deviendra la propriété pleine et entière "
                + "du Locataire à l'issue de cette période.");
        b.para("9.2. Cette période doit être continue et sans interruption. Tout manquement au paiement du loyer pendant six (6) jours consécutifs entraîne "
                + "la rupture du contrat et la remise à zéro du décompte des mois effectués ; une nouvelle période de dix-huit (18) mois devra alors être recommencée.");
    }

    private void termination() {
        b.article("ARTICLE 10 : RÉSILIATION");
        b.para("En cas de non-respect des conditions du présent contrat, le Propriétaire se réserve le droit de résilier le contrat à tout moment, "
                + "notamment en cas de non-paiement des loyers journaliers ou de deux accidents dont la responsabilité du Locataire est engagée.");
    }

    private void dispute() {
        b.article("ARTICLE 11 : LITIGE");
        b.para("Tout conflit né de l'exploitation de la moto sera traité à l'amiable entre le Propriétaire et le Locataire. "
                + "Faute d'entente amiable, le différend sera soumis à la chambre de conciliation et d'arbitrage du Mali (CECAM), à Bamako.");
    }
}
