package com.affiliatelink.affiliate.observability;

/**
 * Issue d'une déclaration de postback (brief 3).
 *
 * <p>Une liste FERMÉE de valeurs, connue à l'avance : elle sert dans les logs (US3)
 * et servira de tag "resultat" à la métrique affiliate.postbacks (US5).
 * Un enum garantit qu'aucune autre valeur ne peut apparaître (cardinalité bornée à 3).</p>
 */
public enum PostbackResultat {

    /** Nouvelle conversion enregistrée. */
    ACCEPTE,

    /** Même déclaration renvoyée : rien de nouveau n'est créé (idempotence). */
    DOUBLON,

    /** Déclaration refusée : la raison dit pourquoi. */
    REFUSE;

    /** Valeur écrite dans les logs et les tags, en minuscules comme dans le brief : "accepte". */
    public String value() {
        return name().toLowerCase();
    }
}
