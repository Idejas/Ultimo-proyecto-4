import java.awt.*
import java.io.File
import javax.swing.*
import javax.swing.border.TitledBorder
import javax.swing.filechooser.FileNameExtensionFilter

// ---------------------------------------------------------------------------
// Entry point
// ---------------------------------------------------------------------------

/**
 * Launch the VeriLang viewer.
 * Optional arg[0]: absolute path to a Rascal-generated ast.json file.
 *
 * Typical workflow:
 *   1. Run mainJSON() or mainJSONErrors() inside the Rascal IDE to produce
 *      instance/output/ast.json (or ast_errors.json).
 *   2. Run this application, browse to that JSON file, and click Load.
 */
fun main(args: Array<String>) {
    val initialPath = if (args.isNotEmpty()) args[0] else ""
    SwingUtilities.invokeLater {
        VeriLangGUI(initialPath).isVisible = true
    }
}

// ---------------------------------------------------------------------------
// Main window
// ---------------------------------------------------------------------------

class VeriLangGUI(initialPath: String = "") : JFrame("VeriLang Viewer") {

    // Service layer
    private val service = VeriLangService(initialPath)

    // Top bar
    private val pathField   = JTextField(initialPath, 44)
    private val browseBtn   = JButton("Browse…")
    private val loadBtn     = JButton("Load")

    // Status banner
    private val statusLabel = JLabel("No file loaded", SwingConstants.CENTER).apply {
        font   = Font("SansSerif", Font.BOLD, 15)
        border = BorderFactory.createCompoundBorder(
            BorderFactory.createMatteBorder(4, 0, 0, 0, Color.LIGHT_GRAY),
            BorderFactory.createEmptyBorder(6, 10, 6, 10)
        )
        isOpaque   = true
        background = UIManager.getColor("Panel.background")
    }

    // Modules tab
    private val moduleNameValue = JLabel("—")
    private val moduleListModel = DefaultListModel<String>()
    private val importsModel    = DefaultListModel<String>()

    // Declarations tab list models
    private val spacesModel      = DefaultListModel<String>()
    private val operatorsModel   = DefaultListModel<String>()
    private val variablesModel   = DefaultListModel<String>()
    private val rulesModel       = DefaultListModel<String>()
    private val expressionsModel = DefaultListModel<String>()

    // Errors tab list models
    private val semErrorsModel = DefaultListModel<String>()
    private val tpErrorsModel  = DefaultListModel<String>()

    // Tabs pane — kept as field so we can update tab titles after load
    private val tabs = JTabbedPane()

    init {
        defaultCloseOperation = EXIT_ON_CLOSE
        layout = BorderLayout(0, 0)
        preferredSize = Dimension(960, 700)
        minimumSize   = Dimension(720, 500)

        add(buildNorthPanel(), BorderLayout.NORTH)

        buildTabs()
        add(tabs, BorderLayout.CENTER)

        browseBtn.addActionListener { browseForFile() }
        loadBtn.addActionListener   { loadAndRefresh() }

        pack()
        setLocationRelativeTo(null)

        if (initialPath.isNotEmpty()) loadAndRefresh()
    }

    // -----------------------------------------------------------------------
    // UI construction
    // -----------------------------------------------------------------------

    private fun buildNorthPanel(): JPanel {
        val panel = JPanel(BorderLayout(0, 0))

        // File toolbar
        val toolbar = JPanel(FlowLayout(FlowLayout.LEFT, 6, 4))
        toolbar.add(JLabel("JSON file:"))
        toolbar.add(pathField)
        toolbar.add(browseBtn)
        toolbar.add(loadBtn)
        panel.add(toolbar, BorderLayout.NORTH)

        // Status banner
        panel.add(statusLabel, BorderLayout.SOUTH)

        return panel
    }

    private fun buildTabs() {
        tabs.addTab("Modules",      buildModulesTab())
        tabs.addTab("Declarations", buildDeclarationsTab())
        tabs.addTab("Errors",       buildErrorsTab())
    }

    /** Tab 1 — module name + list of modules in file + imports */
    private fun buildModulesTab(): JComponent {
        val panel = JPanel(BorderLayout(6, 6))
        panel.border = BorderFactory.createEmptyBorder(8, 8, 8, 8)

        // Module info row
        val infoPanel = JPanel(GridBagLayout())
        infoPanel.border = TitledBorder("Module Info")
        val gbc = GridBagConstraints().apply {
            insets = Insets(3, 6, 3, 6)
            anchor = GridBagConstraints.WEST
        }
        gbc.gridx = 0; gbc.gridy = 0
        infoPanel.add(JLabel("Module name:"), gbc)
        gbc.gridx = 1
        infoPanel.add(moduleNameValue, gbc)

        panel.add(infoPanel, BorderLayout.NORTH)

        // Two side-by-side lists
        val listsRow = JPanel(GridLayout(1, 2, 6, 0))
        listsRow.add(makeListPanel("Modules in file", moduleListModel))
        listsRow.add(makeListPanel("Imported modules  (using …)", importsModel))
        panel.add(listsRow, BorderLayout.CENTER)

        return panel
    }

    /** Tab 2 — spaces, operators, variables, rules, expressions */
    private fun buildDeclarationsTab(): JComponent {
        val panel = JPanel(GridLayout(3, 2, 6, 6))
        panel.border = BorderFactory.createEmptyBorder(8, 8, 8, 8)

        panel.add(makeListPanel("Spaces",      spacesModel))
        panel.add(makeListPanel("Operators",   operatorsModel))
        panel.add(makeListPanel("Variables",   variablesModel))
        panel.add(makeListPanel("Rules",       rulesModel))
        panel.add(makeListPanel("Expressions", expressionsModel))
        panel.add(JPanel()) // empty cell to fill the 3×2 grid

        return panel
    }

    /** Tab 3 — semantic errors + TypePal errors */
    private fun buildErrorsTab(): JComponent {
        val panel = JPanel(GridLayout(1, 2, 6, 0))
        panel.border = BorderFactory.createEmptyBorder(8, 8, 8, 8)

        panel.add(makeListPanel("Semantic Errors  (Checker)", semErrorsModel))
        panel.add(makeListPanel("Type Errors  (TypePal)",     tpErrorsModel))

        return panel
    }

    private fun makeListPanel(title: String, model: DefaultListModel<String>): JPanel {
        val p = JPanel(BorderLayout())
        p.border = TitledBorder(title)
        val list = JList(model)
        list.selectionMode = ListSelectionModel.SINGLE_SELECTION
        p.add(JScrollPane(list), BorderLayout.CENTER)
        return p
    }

    // -----------------------------------------------------------------------
    // Actions
    // -----------------------------------------------------------------------

    private fun browseForFile() {
        val chooser = JFileChooser()
        chooser.dialogTitle = "Select VeriLang AST JSON file"
        chooser.fileFilter  = FileNameExtensionFilter("JSON files (*.json)", "json")

        // Start in the directory of the current path if it exists
        val current = File(pathField.text.trim())
        if (current.parentFile?.isDirectory == true) chooser.currentDirectory = current.parentFile

        if (chooser.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) {
            pathField.text = chooser.selectedFile.absolutePath
            loadAndRefresh()
        }
    }

    private fun loadAndRefresh() {
        val path = pathField.text.trim()
        if (path.isEmpty()) {
            warn("Please enter or browse to a JSON file generated by Rascal.")
            return
        }

        service.jsonPath = path
        val result = service.load()

        if (result.isFailure) {
            setStatus("ERROR: ${result.exceptionOrNull()?.message}", StatusKind.ERROR)
            return
        }

        refreshUI()
    }

    // -----------------------------------------------------------------------
    // UI refresh after a successful load
    // -----------------------------------------------------------------------

    private fun refreshUI() {
        val d = service.data

        // ----- Status banner ------------------------------------------------
        when (d.parseStatus) {
            "ok"   -> setStatus("PARSER STATUS:  OK", StatusKind.OK)
            "fail" -> setStatus("PARSER STATUS:  FAIL   —   ${d.parseError}", StatusKind.FAIL)
            else   -> setStatus("PARSER STATUS:  ${d.parseStatus}", StatusKind.NEUTRAL)
        }

        // ----- Modules tab --------------------------------------------------
        moduleNameValue.text = d.moduleName.ifEmpty { "(none)" }

        fillModel(moduleListModel, if (d.moduleName.isNotEmpty()) listOf(d.moduleName) else emptyList())
        fillModel(importsModel,    d.imports)

        // ----- Declarations tab ---------------------------------------------
        fillModel(spacesModel,      d.spaces)
        fillModel(operatorsModel,   d.operators)
        fillModel(variablesModel,   d.variables)
        fillModel(rulesModel,       d.rules)
        fillModel(expressionsModel, d.expressions)

        // ----- Errors tab ---------------------------------------------------
        fillModel(semErrorsModel, d.semanticErrors)
        fillModel(tpErrorsModel,  d.typePalErrors)

        // Highlight the Errors tab if there is anything to review
        val errTitle = if (service.hasAnyErrors) "Errors  ⚠" else "Errors"
        tabs.setTitleAt(2, errTitle)

        revalidate()
        repaint()
    }

    // -----------------------------------------------------------------------
    // Helpers
    // -----------------------------------------------------------------------

    private enum class StatusKind { OK, FAIL, ERROR, NEUTRAL }

    private fun setStatus(text: String, kind: StatusKind) {
        statusLabel.text = text
        statusLabel.foreground = when (kind) {
            StatusKind.OK      -> Color(0, 130, 0)
            StatusKind.FAIL    -> Color(180, 0, 0)
            StatusKind.ERROR   -> Color(130, 0, 130)
            StatusKind.NEUTRAL -> Color.DARK_GRAY
        }
        val bg = when (kind) {
            StatusKind.OK      -> Color(220, 255, 220)
            StatusKind.FAIL    -> Color(255, 220, 220)
            StatusKind.ERROR   -> Color(245, 220, 245)
            StatusKind.NEUTRAL -> UIManager.getColor("Panel.background")
        }
        statusLabel.background = bg
    }

    private fun fillModel(model: DefaultListModel<String>, items: List<String>) {
        model.clear()
        if (items.isEmpty()) model.addElement("(none)") else items.forEach(model::addElement)
    }

    private fun warn(msg: String) =
        JOptionPane.showMessageDialog(this, msg, "VeriLang Viewer", JOptionPane.WARNING_MESSAGE)
}
