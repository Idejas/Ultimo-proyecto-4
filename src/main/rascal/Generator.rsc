module Generator

import IO;
import List;
import String;
import ParseTree;
import Syntax;
import Checker;
import TPChecker;

void main() {
    loc inFile  = |project://Proyecto2Verilang-main/instance/spec_verilang.vl|;
    loc outFile = |project://Proyecto2Verilang-main/instance/output/summary.txt|;

    println("Parsing <inFile>...");
    start[Module] cst = parse(#start[Module], inFile);

    str result = generateSummary(cst);
    println(result);

    println("=== Semantic Check ===");
    list[str] errors = checkVeriLang(cst);
    str semanticResult = "";
    if (errors == []) {
        println("No semantic errors found.");
        semanticResult = "No semantic errors found.";
    }
    else {
        println("Semantic errors found:");
        semanticResult = "Semantic errors found:\n";
        for (str e <- errors) {
            println("  - <e>");
            semanticResult += "  - <e>\n";
        }
    }

    println("\n=== TypePal Check ===");
    TModel tm = TModelFromTree(cst);
    list[Message] msgs = getMessages(tm);
    str typepalResult = "";
    if (msgs == []) {
        println("[TypePal] TModel OK - no errors");
        typepalResult = "[TypePal] TModel OK - no errors";
    }
    else {
        typepalResult = "[TypePal] Messages:\n";
        for (msg <- msgs) {
            if (!(msg is info)) {
                println("  - <msg>");
                typepalResult += "  - <msg>\n";
            }
        }
        if (typepalResult == "[TypePal] Messages:\n") {
            println("[TypePal] TModel OK - no errors");
            typepalResult = "[TypePal] TModel OK - no errors";
        }
    }

    str fullOutput = result +
        "=== Semantic Check ===\n" + semanticResult + "\n" +
        "=== TypePal Check ===\n" + typepalResult + "\n";

    writeFile(outFile, fullOutput);
    println("\nWritten to <outFile>");
}

str generateSummary(cst) {
    rVal =
        "=== VeriLang Module Summary ===
        'Module: <getModuleName(cst)>
        'Imports:
        '  <printImports(cst)>
        'Spaces:
        '  <printSpaces(cst)>
        'Operators:
        '  <printOperators(cst)>
        'Variables:
        '  <printVars(cst)>
        'Rules:
        '  <printRules(cst)>
        'Expressions:
        '  <printExpressions(cst)>
        '===============================
        '";
    return rVal;
}

str getModuleName(cst) {
    if (/(Module) `defmodule <ID name> <Import* _> <Declaration* _> end` := cst)
        return "<name>";
    return "unknown";
}

str printImports(cst) {
    rVal = [];
    for (/(Import) `using <ID name>` := cst)
        rVal += "using <name>";
    return isEmpty(rVal) ? "(none)" : intercalate("\n  ", rVal);
}

str printSpaces(cst) {
    rVal = [];
    for (/(DefSpace) `defspace <ID name> end` := cst)
        rVal += "<name>";
    for (/(DefSpace) `defspace <ID name> \< <ID base> end` := cst)
        rVal += "<name> \< <base>";
    return isEmpty(rVal) ? "(none)" : intercalate("\n  ", rVal);
}

str printOperators(cst) {
    rVal = [];
    for (/(DefOperator) `defoperator <ID name> : <Type tp> end` := cst)
        rVal += "<name> : <tp>";
    for (/(DefOperator) `defoperator <ID name> : <Type tp> <AttributeBlock _> end` := cst)
        rVal += "<name> : <tp> [attrs]";
    return isEmpty(rVal) ? "(none)" : intercalate("\n  ", rVal);
}

str printVars(cst) {
    rVal = [];
    for (/(VarDef) `<ID name> : <Type tp>` := cst)
        rVal += "<name> : <tp>";
    return isEmpty(rVal) ? "(none)" : intercalate("\n  ", rVal);
}

str printRules(cst) {
    rVal = [];
    for (/(DefRule) `defrule <OperatorApp lhs> -\> <OperatorApp rhs> end` := cst)
        rVal += "<lhs> -\> <rhs>";
    return isEmpty(rVal) ? "(none)" : intercalate("\n  ", rVal);
}

str printExpressions(cst) {
    rVal = [];
    for (/(DefExpression) `defexpression <Expression expr> end` := cst)
        rVal += "<expr>";
    for (/(DefExpression) `defexpression <Expression expr> <AttributeBlock _> end` := cst)
        rVal += "<expr> [attrs]";
    return isEmpty(rVal) ? "(none)" : intercalate("\n  ", rVal);
}

// ============================================================
//  JSON Export  (used by the Kotlin GUI via VeriLangService)
// ============================================================

// Escape a string value for embedding inside a JSON string literal.
str escJson(str s) {
    s = replaceAll(s, "\\", "\\\\");
    s = replaceAll(s, "\"", "\\\"");
    s = replaceAll(s, "\n", "\\n");
    s = replaceAll(s, "\r", "");
    return s;
}

// Produce a JSON array of strings.
str toJsonArr(list[str] items) {
    if (isEmpty(items)) return "[]";
    return "[" + intercalate(", ", ["\"<escJson(i)>\"" | i <- items]) + "]";
}

list[str] importsList(cst) {
    list[str] r = [];
    for (/(Import) `using <ID n>` := cst)
        r += ["<n>"];
    return r;
}

list[str] spacesList(cst) {
    list[str] r = [];
    for (/(DefSpace) `defspace <ID n> end` := cst)
        r += ["<n>"];
    for (/(DefSpace) `defspace <ID n> \< <ID b> end` := cst)
        r += ["<n> \< <b>"];
    return r;
}

list[str] operatorsList(cst) {
    list[str] r = [];
    for (/(DefOperator) `defoperator <ID n> : <Type t> end` := cst)
        r += ["<n> : <t>"];
    for (/(DefOperator) `defoperator <ID n> : <Type t> <AttributeBlock a> end` := cst)
        r += ["<n> : <t> <a>"];
    return r;
}

list[str] varsList(cst) {
    list[str] r = [];
    for (/(VarDef) `<ID n> : <Type t>` := cst)
        r += ["<n> : <t>"];
    return r;
}

list[str] rulesList(cst) {
    list[str] r = [];
    for (/(DefRule) `defrule <OperatorApp lh> -\> <OperatorApp rh> end` := cst)
        r += ["<lh> -\> <rh>"];
    return r;
}

list[str] expressionsList(cst) {
    list[str] r = [];
    for (/(DefExpression) `defexpression <Expression e> end` := cst)
        r += ["<e>"];
    for (/(DefExpression) `defexpression <Expression e> <AttributeBlock _> end` := cst)
        r += ["<e> [attrs]"];
    return r;
}

str buildJson(str status, str errMsg, str modName,
              list[str] imp, list[str] sp, list[str] ops,
              list[str] vs,  list[str] rls, list[str] exps,
              list[str] semErrs, list[str] tpErrs) =
    "{\n" +
    "  \"parseStatus\": \"<escJson(status)>\",\n" +
    "  \"parseError\": \"<escJson(errMsg)>\",\n" +
    "  \"moduleName\": \"<escJson(modName)>\",\n" +
    "  \"imports\": <toJsonArr(imp)>,\n" +
    "  \"spaces\": <toJsonArr(sp)>,\n" +
    "  \"operators\": <toJsonArr(ops)>,\n" +
    "  \"variables\": <toJsonArr(vs)>,\n" +
    "  \"rules\": <toJsonArr(rls)>,\n" +
    "  \"expressions\": <toJsonArr(exps)>,\n" +
    "  \"semanticErrors\": <toJsonArr(semErrs)>,\n" +
    "  \"typePalErrors\": <toJsonArr(tpErrs)>\n" +
    "}";

// Entry point: parse spec_verilang.vl and write ast.json
void mainJSON() {
    loc inFile  = |project://Proyecto2Verilang-main/instance/spec_verilang.vl|;
    loc outFile = |project://Proyecto2Verilang-main/instance/output/ast.json|;
    exportToJSON(inFile, outFile);
}

// Entry point: parse spec_verilang_errors.vl and write ast_errors.json
void mainJSONErrors() {
    loc inFile  = |project://Proyecto2Verilang-main/instance/spec_verilang_errors.vl|;
    loc outFile = |project://Proyecto2Verilang-main/instance/output/ast_errors.json|;
    exportToJSON(inFile, outFile);
}

// Parse inFile and export the full analysis as JSON to outFile.
// On parse failure the JSON still records parseStatus="fail" and the error.
void exportToJSON(loc inFile, loc outFile) {
    println("Exporting <inFile> to JSON...");
    str json = "";
    try {
        start[Module] cst = parse(#start[Module], inFile);
        str modName       = getModuleName(cst);
        list[str] imp     = importsList(cst);
        list[str] sp      = spacesList(cst);
        list[str] ops     = operatorsList(cst);
        list[str] vs      = varsList(cst);
        list[str] rls     = rulesList(cst);
        list[str] exps    = expressionsList(cst);
        list[str] semErrs = checkVeriLang(cst);
        TModel tm         = TModelFromTree(cst);
        list[Message] msgs = getMessages(tm);
        list[str] tpErrs  = ["<m>" | m <- msgs, !(m is info)];
        json = buildJson("ok", "", modName, imp, sp, ops, vs, rls, exps, semErrs, tpErrs);
    } catch value e: {
        json = buildJson("fail", "<e>", "", [], [], [], [], [], [], [], []);
    }
    writeFile(outFile, json);
    println("JSON written to <outFile>");
}