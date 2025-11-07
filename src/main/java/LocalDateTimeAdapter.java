import java.lang.reflect.Type;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

import com.google.gson.JsonDeserializationContext;
import com.google.gson.JsonDeserializer;
import com.google.gson.JsonElement;
import com.google.gson.JsonParseException;
import com.google.gson.JsonPrimitive;
import com.google.gson.JsonSerializationContext;
import com.google.gson.JsonSerializer;

/*
 * LocalDateTimeAdapter.java
 * -------------------------
 * Gson necesita ayuda para convertir objetos `LocalDateTime` a JSON y
 * viceversa porque no existe un conversor por defecto para ese tipo.
 *
 * Este adaptador define cómo serializar (LocalDateTime -> String)
 * y deserializar (String -> LocalDateTime) usando el formato ISO_LOCAL_DATE_TIME.
 *
 * Nota para principiantes: registrar este adaptador en `GsonBuilder`
 * permite guardar/leer fechas en archivos JSON sin errores.
 */
public class LocalDateTimeAdapter implements JsonSerializer<LocalDateTime>, JsonDeserializer<LocalDateTime> {
    private static final DateTimeFormatter formatter = DateTimeFormatter.ISO_LOCAL_DATE_TIME;

    @Override
    public JsonElement serialize(LocalDateTime src, Type typeOfSrc, JsonSerializationContext context) {
        return new JsonPrimitive(formatter.format(src));
    }

    @Override
    public LocalDateTime deserialize(JsonElement json, Type typeOfT, JsonDeserializationContext context)
            throws JsonParseException {
        return LocalDateTime.parse(json.getAsString(), formatter);
    }
}