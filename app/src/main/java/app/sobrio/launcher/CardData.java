package app.sobrio.launcher;

import java.util.ArrayList;
import java.util.List;

/** Lo que muestran las tarjetas, ya traducido y listo para dibujar. */
final class CardData {
    static final class Event {
        final String time, title;
        final long id, begin, end;
        Event(String time, String title, long id, long begin, long end) {
            this.time = time;
            this.title = title;
            this.id = id;
            this.begin = begin;
            this.end = end;
        }
    }

    // Reloj
    String weekday = "", day = "", time = "", greeting = "";
    int hour, minute;
    String shortDate = "";
    // Calendario del mes: título, iniciales, huecos antes del día 1, días y día de hoy
    String monthTitle = "";
    String[] weekLetters = new String[0];
    int monthOffset, monthDays, monthToday;
    // Mensaje
    String hello = "", phrase = "";
    // Batería
    String batteryTitle = "", batteryState = "";
    int battery = -1;
    // Clima
    boolean weatherReady;
    String weatherHint = "", temperature = "", sky = "", city = "", range = "";
    int skyKind;
    double[] hourly = new double[0];
    String[] hourLabels = new String[0];
    // Agenda
    String agendaTitle = "", agendaHint = "";
    List<Event> events = new ArrayList<>();
    // Tiempo de pantalla
    String usageTitle = "", usageHint = "", usageToday = "";
    long[] usageDays = new long[0];
    String[] dayLetters = new String[0];
    // Almacenamiento
    String storageTitle = "", storageDetail = "";
    int storageUsed;
    // Música
    String musicTitle = "";
    boolean playing;
    // Accesos rápidos
    boolean wifi, bluetooth, torch, location, rotation;
}
