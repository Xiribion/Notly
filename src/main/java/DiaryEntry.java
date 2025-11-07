import java.time.LocalDateTime;

/*
 * DiaryEntry.java
 * ----------------
 * Modelo de datos simple que representa una entrada del diario.
 *
 * Campos:
 * - date: fecha y hora de la entrada (LocalDateTime).
 * - content: el texto escrito por el usuario.
 * - mood: una etiqueta corta que describe el estado de ánimo.
 *
 * Uso para principiantes: este tipo de clases suelen llamarse "DTO" o
 * "POJO" y se usan para transportar datos entre la UI y la capa de
 * persistencia (por ejemplo, guardarlo en JSON).
 */
public class DiaryEntry {
    private final LocalDateTime date;
    private final String content;
    private final String mood;

    public DiaryEntry(LocalDateTime date, String content, String mood) {
        this.date = date;
        this.content = content;
        this.mood = mood;
    }

    public LocalDateTime getDate() {
        return date;
    }

    public String getContent() {
        return content;
    }

    public String getMood() {
        return mood;
    }
}