package pe.edu.utp.tmspaucars.services.guia;

public class GuiaDuplicadaException extends RuntimeException {

    public GuiaDuplicadaException(String mensaje) {
        super(mensaje);
    }

    public GuiaDuplicadaException(String mensaje, Throwable causa) {
        super(mensaje, causa);
    }
}
