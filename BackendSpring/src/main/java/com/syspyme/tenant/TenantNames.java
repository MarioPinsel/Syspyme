package com.syspyme.tenant;

public final class TenantNames {

    private TenantNames() {
    }

    public static String normalizeDbName(String companyName) {
        String slug = String.valueOf(companyName)
                .trim()
                .toLowerCase()
                .replaceAll("\\s+", "")
                .replaceAll("[^a-z0-9]", "");
        if (slug.length() > 63) {
            slug = slug.substring(0, 63);
        }
        return slug.isBlank() ? "empresa" : slug;
    }

    public static boolean isSafeDbName(String dbName) {
        return dbName != null && dbName.matches("[a-z0-9_]+");
    }
}
