package com.ndzela.admin.audit.domain;

public enum AuditedPage {
    DASHBOARD("Tableau de bord"), PAYMENTS("Suivi paiements"), ARREARS("Gérer impayés"),
    PAYMENTS_HISTORY("Historique"), EARNINGS("Total encaissé"), CHARGING("Recharges"),
    FREE_CHARGING("Gratuité"), DRIVERS("Chauffeurs"), VEHICLES("Véhicules"), CONTRACTS("Contrats"),
    INQUIRIES("Candidatures"), USERS("Utilisateurs"), ROLES("Rôles et permissions"), AUDIT("Journal d'audit"),
    NOTIFICATIONS("Notifications"), PROFILE("Profil"), SETTINGS("Paramètres");

    private final String label;

    AuditedPage(String label) { this.label = label; }

    public String label() { return label; }
}
