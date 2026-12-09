package com.nigma.gymwise.GymWise.constants;

public class QueryConstants {

    public static final String userFindEmailDateExpired = "SELECT DISTINCT up.email FROM user_profile up " +
            "INNER JOIN user_membership um ON um.fk_id_user = up.pk_id_user " +
            "WHERE (up.fk_id_rol = 3 OR up.fk_id_rol IS NULL) " +
            "AND um.active = true " +
            "AND (um.expiration_date IS NULL OR um.expiration_date >= CURRENT_DATE) " +
            "AND NOT EXISTS ( " +
            "    SELECT 1 FROM ia_recommendation ir " +
            "    WHERE ir.fk_id_user = up.pk_id_user " +
            "    AND ir.date_created >= (CURRENT_DATE - INTERVAL '28 days') " +
            ")";

    public static final String findDataPlanUser = "SELECT\n" +
            "\tUP.PK_ID_USER,\n" +
            "\tCAST(DATE_PART('year', AGE(CURRENT_DATE, UP.birthdate)) AS int) AS AGE,\n" +
            "\tUM.UM_WEIGHT AS WEIGHT,\n" +
            "\tCOALESCE(UPR.GOAL, 'Acondicionamiento físico general') AS GOAL,\n" +
            "\tCOALESCE(UPR.LIMITATIONS, 'Ninguna') AS LIMITATION\n" +
            "FROM\n" +
            "\tUSER_PROFILE UP\n" +
            "\tLEFT JOIN USER_PREFERENCES UPR ON UPR.FK_ID_USER = UP.PK_ID_USER\n" +
            "\tLEFT JOIN USER_MEASURES UM ON UM.FK_ID_USER = UP.PK_ID_USER\n" +
            "WHERE\n" +
            "\tEMAIL = :email\n" +
            "ORDER BY UM.date_created DESC NULLS LAST, UM.pk_id_progress DESC NULLS LAST\n" +
            "LIMIT 1";

    private QueryConstants(){}

}
