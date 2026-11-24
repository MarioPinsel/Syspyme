package com.syspyme.sale;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;

import org.springframework.stereotype.Service;

@Service
public class CufeService {

    public String generate(String numFac, String fecFac, String horFac, String valFac, String valImp1,
            String valImp2, String valImp3, String valTot, String nitFE, String numAdq, String clTec,
            String tipoAmbiente) {
        String cadena = numFac + fecFac + horFac + valFac
                + "01" + valImp1 + "04" + valImp2 + "03" + valImp3
                + valTot + nitFE + numAdq + clTec + tipoAmbiente;
        try {
            byte[] digest = MessageDigest.getInstance("SHA-384").digest(cadena.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().withUpperCase().formatHex(digest);
        } catch (Exception exception) {
            throw new IllegalStateException("No se pudo generar el CUFE", exception);
        }
    }
}
