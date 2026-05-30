import com.google.gson.Gson
import java.io.File

/**
 * Data class that mirrors the JSON structure produced by Generator.rsc exportToJSON().
 * All fields have default values so Gson can construct the object even when some keys
 * are absent (e.g., on a parse-fail JSON that has empty lists).
 */
data class VeriLangData(
    val parseStatus: String     = "unknown",
    val parseError: String      = "",
    val moduleName: String      = "",
    val imports: List<String>   = emptyList(),
    val spaces: List<String>    = emptyList(),
    val operators: List<String> = emptyList(),
    val variables: List<String> = emptyList(),
    val rules: List<String>     = emptyList(),
    val expressions: List<String> = emptyList(),
    val semanticErrors: List<String> = emptyList(),
    val typePalErrors: List<String>  = emptyList()
)

/**
 * Service that opens a VeriLang JSON analysis file produced by Rascal and exposes
 * its contents to the GUI.  Call load() before reading any properties.
 *
 * Usage:
 *   val svc = VeriLangService("/path/to/ast.json")
 *   val ok  = svc.load()
 *   if (ok) println(svc.data.moduleName)
 */
class VeriLangService(var jsonPath: String) {

    private val gson = Gson()

    /** The last successfully loaded analysis data, or a blank default. */
    var data: VeriLangData = VeriLangData()
        private set

    /**
     * Load and parse the JSON file at [jsonPath].
     * Returns true on success; on failure [data] retains its previous value and
     * the returned Result carries the exception.
     */
    fun load(): Result<Unit> = runCatching {
        val file = File(jsonPath)
        require(file.exists()) { "File not found: $jsonPath" }
        require(file.canRead()) { "Cannot read file: $jsonPath" }
        data = gson.fromJson(file.readText(), VeriLangData::class.java)
            ?: throw IllegalStateException("JSON deserialization returned null")
    }

    // --- Convenience accessors --------------------------------------------------

    val isParsedOk: Boolean
        get() = data.parseStatus == "ok"

    /** List containing the module name defined in the file (at most one in VeriLang). */
    val moduleNames: List<String>
        get() = if (data.moduleName.isNotEmpty()) listOf(data.moduleName) else emptyList()

    val hasSemanticErrors: Boolean
        get() = data.semanticErrors.isNotEmpty()

    val hasTypePalErrors: Boolean
        get() = data.typePalErrors.isNotEmpty()

    val hasAnyErrors: Boolean
        get() = hasSemanticErrors || hasTypePalErrors
}
