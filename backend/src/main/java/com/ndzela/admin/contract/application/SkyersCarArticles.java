package com.ndzela.admin.contract.application;

import com.ndzela.admin.common.text.ColorNames;
import com.ndzela.admin.contract.domain.Contract;
import com.ndzela.admin.contract.domain.snapshot.ContractSnapshot;

import java.util.List;

import static com.ndzela.admin.contract.application.PdfBlocks.fcfa;
import static com.ndzela.admin.contract.application.PdfBlocks.row;

// Mali's car contract: day-to-day tacit renewal, no caution, no ownership transfer, a 14h daily cap
// billed at 2 500 FCFA per extra hour. Follows "contract car.docx"; every data field comes from the
// snapshot, never the sample document's own names, phone numbers, plate or VIN.
final class SkyersCarArticles {
    private final PdfBlocks b;
    private final Contract contract;
    private final ContractSnapshot s;

    SkyersCarArticles(PdfBlocks blocks, Contract contract, ContractSnapshot snapshot) {
        this.b = blocks;
        this.contract = contract;
        this.s = snapshot;
    }

    void write() {
        object();
        vehicle();
        duration();
        financial();
        owner();
        usage();
        restitution();
        termination();
        dispute();
    }

    private void object() {
        b.article("ARTICLE 1 : OBJET DU CONTRAT");
        b.para("1.1. Le présent contrat a pour objet la mise à disposition d'un véhicule électrique dans le cadre d'une location.");
        b.para("1.2. Pendant toute la durée de la location, le véhicule reste la propriété exclusive de " + s.bailleur().legalName() + ".");
    }

    private void vehicle() {
        var v = s.vehicle();
        b.article("ARTICLE 2 : DÉSIGNATION ET IDENTIFICATION DU VÉHICULE");
        b.grid(List.of(row("Caractéristique", "Valeur"), row("Marque", v.brand()), row("Modèle", v.model()), row("N° véhicule", v.fleetNumber()),
                row("Immatriculation", v.plate()), row("Couleur", ColorNames.of(v.color())), row("N° de série (VIN)", v.vin() == null ? "Non renseigné" : v.vin()),
                row("Année", String.valueOf(v.year()))), true);
    }

    private void duration() {
        b.article("ARTICLE 3 : DURÉE DE LA LOCATION");
        b.para("La location est conclue pour une durée d'un (1) jour, tacitement renouvelable chaque jour sauf résiliation par l'une des parties.");
    }

    private void financial() {
        b.article("ARTICLE 4 : MONTANT DE LA LOCATION");
        b.grid(List.of(row("Désignation", "Valeur"), row("Loyer journalier", fcfa(contract.getDailyRent())), row("Échéance", "Payable à la fin de la journée"),
                row("Limite d'utilisation", "14 heures par jour")), true);
        b.para("En cas de dépassement de la limite des quatorze (14) heures, le Locataire s'engage à verser " + fcfa(new java.math.BigDecimal("2500")) + " par heure excédée. "
                + "Le décompte de l'heure commence à compter de l'heure à laquelle le véhicule a été mis à disposition du Locataire.");
    }

    private void owner() {
        b.article("ARTICLE 5 : OBLIGATIONS DU PROPRIÉTAIRE");
        b.para("Le Propriétaire s'engage, avant la mise à disposition du véhicule, à respecter et à mettre à jour toutes les formalités administratives "
                + "en lien avec le véhicule (carte grise, vignette, visite technique, assurance).");
        b.para("Le Propriétaire est responsable de la maintenance et de la réparation du véhicule, sauf lorsque la panne relève de la responsabilité du Locataire.");
        b.para("La première recharge électrique de la journée est prise en charge par le Propriétaire ; les recharges suivantes sont facturées au Locataire à raison de "
                + fcfa(new java.math.BigDecimal("10000")) + ".");
    }

    private void usage() {
        b.article("ARTICLE 6 : CONDITIONS D'UTILISATION DU VÉHICULE");
        b.bullet("Utiliser le véhicule conformément au présent contrat et respecter le Code de la route ;");
        b.bullet("Présenter un permis de conduire valide, n° " + s.licence().number() + ", catégorie " + s.licence().category() + " ;");
        b.bullet("Ne pas exercer d'activité illégale ; le véhicule est à utiliser uniquement dans le district de Bamako et son environnement ;");
        b.bullet("Ramener le véhicule à la recharge lorsque le niveau de batterie descend à 20 % ;");
        b.bullet("Être la seule personne autorisée à conduire le véhicule, sauf autorisation écrite préalable du Propriétaire ;");
        b.bullet("Informer immédiatement le Propriétaire de tout problème affèrent au véhicule (panne, accident, saisie) ;");
        b.bullet("Rendre le véhicule propre chaque jour après utilisation.");
    }

    private void restitution() {
        b.article("ARTICLE 7 : RESTITUTION DU VÉHICULE");
        b.para("Le Locataire s'engage à restituer le véhicule dans le même état qu'il l'a reçu, à l'adresse du Propriétaire, et à s'assurer de sa propreté.");
    }

    private void termination() {
        b.article("ARTICLE 8 : RÉSILIATION");
        b.para("En cas de non-respect des conditions du présent contrat, le Propriétaire se réserve le droit de résilier le contrat à tout moment.");
        b.bullet("Véhicule mal entretenu, par des vices ou problèmes non déclarés ;");
        b.bullet("Non-paiement des recettes journalières ;");
        b.bullet("Deux accidents dont la responsabilité du Locataire est engagée (retrait automatique).");
        b.para("Le Propriétaire se réserve le droit de retirer le véhicule à un Locataire pour des raisons qui lui sont propres, sans préavis.");
    }

    private void dispute() {
        b.article("ARTICLE 9 : LITIGE");
        b.para("Tout conflit né de l'exploitation du véhicule sera traité à l'amiable entre le Propriétaire et le Locataire. "
                + "Faute d'entente amiable, le différend sera soumis à la chambre de conciliation et d'arbitrage du Mali (CECAM), à Bamako.");
    }
}
