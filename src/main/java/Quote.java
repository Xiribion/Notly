/*
 * Quote.java
 * ----------------
 * Clase simple que representa una frase o cita con su autor.
 * Está diseñada para ser usada por `NotlyApp` al cargar frases desde
 * el archivo JSON `quotes.json`.
 *
 * Explicación para principiantes:
 * - `text`: texto principal de la cita.
 * - `author`: nombre del autor (o "Anónimo").
 * - El método `toString()` devuelve una representación legible
 *   "texto - autor" que facilita mostrar la cita en la UI.
 */
public class Quote {
    private final String text;
    private final String author;

    public Quote(String text, String author) {
        this.text = text;
        this.author = author;
    }

    public String getText() {
        return text;
    }

    public String getAuthor() {
        return author;
    }

    @Override
    public String toString() {
        return text + " - " + author;
    }
}