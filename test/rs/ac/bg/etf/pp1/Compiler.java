package rs.ac.bg.etf.pp1;

import java.io.Reader;
import java.io.File;
import java.io.FileReader;
import java.io.IOException;
import java.io.BufferedReader;
import java.io.FileOutputStream;

import org.apache.log4j.Logger;
import org.apache.log4j.xml.DOMConfigurator;

import rs.ac.bg.etf.pp1.ast.*;
import rs.ac.bg.etf.pp1.util.Log4JUtils;
import java_cup.runtime.*;
import rs.etf.pp1.symboltable.*;
import rs.etf.pp1.symboltable.concepts.Obj;
import rs.etf.pp1.symboltable.concepts.Struct;

import rs.etf.pp1.mj.runtime.*;

public class Compiler {
//     static {
//         DOMConfigurator.configure(Log4JUtils.instance().findLoggerConfigFile());
//         Log4JUtils.instance().prepareLogFile(Logger.getRootLogger());
//     }

    public static void main(String[] args) throws Exception {
        
        // Logger log = Logger.getLogger(Compiler.class);

        Reader br = null;

        try {
            File sourceCode = new File("/home/adios/Documents/etf/pp1/projekat/projekat/test/program.mj");
            // log.info("Compiling source file: " + sourceCode.getAbsolutePath());

            br = new BufferedReader(new FileReader(sourceCode));
            Yylex lexer = new Yylex(br);

            MJParser parser = new MJParser(lexer);
            Symbol s = parser.parse();  // pocetak parsiranja

            Program prog = (Program)(s.value);

            System.out.println(prog.toString(""));
            System.out.println("============================================");

            // log.info(prog.toString(""));
            // log.info("============================================");

            if(!parser.errorDetected) {
                System.out.println("Parsing completed successfully!");
                // log.info("Parsing completed successfully!");

            } else {
                System.err.println("Parsing failed!");
                // log.error("Parsing failed!");
                return;
            }

            /* symbol table initialization */
            Tab.init();

            // add boolean type (it's not predefined in symboltable jar )
            Struct boolType = new Struct(Struct.Bool);
            Obj boolObj = Tab.insert(Obj.Type, "bool", boolType);
            boolObj.setAdr(-1);
            boolObj.setLevel(-1); // universal level

            /* semantic analysis */
            SemanticAnalyzer semanticAnalyzer = new SemanticAnalyzer();
            prog.traverseBottomUp(semanticAnalyzer);

            if(semanticAnalyzer.isErrorDetected()) {
                System.err.println("Semantic analysis failed due to errors.");
                // log.error("Semantic analysis failed due to errors.");
                return;
            } else {
                System.out.println("Semantic analysis completed successfully!");
                // log.info("Semantic analysis completed successfully!");
            }

            /* symbol table */
            Tab.dump();


            /* code generation */

            File objFile = new File("/home/adios/Documents/etf/pp1/projekat/projekat/test/program.obj");
            if(objFile.exists()) {
                objFile.delete();
            }

            CodeGenerator codeGenerator = new CodeGenerator();
            prog.traverseBottomUp(codeGenerator);
            Code.dataSize = semanticAnalyzer.nVars;
            Code.mainPc = codeGenerator.getMainPc();
            Code.write(new FileOutputStream(objFile));

            System.out.println("Code generation completed successfully! Object file created at: " + objFile.getAbsolutePath());
            // log.info("Code generation completed successfully! Object file created at: " + objFile.getAbsolutePath());

        }
        finally {
            if (br != null) {
                try { br.close(); } 
                catch (IOException e1) { e1.printStackTrace(); }
            }
        }
    }
}
