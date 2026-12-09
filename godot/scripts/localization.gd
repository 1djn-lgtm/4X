extends Node

var language := "ru"
var translations: Dictionary = {}
var settings := ConfigFile.new()

func _ready() -> void:
    _load_translations()
    _load_settings()

func _load_translations() -> void:
    translations.clear()
    var file = FileAccess.open("res://localization/strings.tsv", FileAccess.READ)
    if file == null:
        return
    while not file.eof_reached():
        var row = file.get_csv_line("\t")
        if row.size() >= 3 and row[0] != "key":
            translations[row[0]] = {"en": row[1], "es": row[2]}

func _load_settings() -> void:
    settings.load("user://settings.cfg")
    language = str(settings.get_value("game", "language", "ru"))
    if language not in ["ru", "en", "es"]:
        language = "ru"

func translate(source: String) -> String:
    if language == "ru" or source.is_empty():
        return source
    if translations.has(source):
        return str(translations[source].get(language, source))
    var result := source
    var keys: Array = translations.keys()
    keys.sort_custom(func(a, b): return str(a).length() > str(b).length())
    for key in keys:
        var translated = str(translations[key].get(language, key))
        var token = str(key)
        if result.contains(token):
            result = result.replace(token, translated)
        var upper = token.to_upper()
        if upper != token and result.contains(upper):
            result = result.replace(upper, translated.to_upper())
    return result

func cycle_language() -> String:
    language = "en" if language == "ru" else ("es" if language == "en" else "ru")
    settings.set_value("game", "language", language)
    settings.save("user://settings.cfg")
    return language

func language_name() -> String:
    return {"ru":"Русский", "en":"English", "es":"Español"}.get(language, "Русский")
