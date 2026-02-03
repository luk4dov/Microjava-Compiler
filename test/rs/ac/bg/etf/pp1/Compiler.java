package rs.ac.bg.etf.pp1;

import java.io.Reader;
import java.io.File;
import java.io.FileReader;
import java.io.IOException;
import java.io.BufferedReader;

import org.apache.log4j.Logger;
import org.apache.log4j.xml.DOMConfigurator;

import rs.ac.bg.etf.pp1.ast.Program;
import rs.ac.bg.etf.pp1.util.Log4JUtils;
import java_cup.runtime.*;

public class Compiler {
    // static {
    //     DOMConfigurator.configure(Log4JUtils.instance().findLoggerConfigFile());
    //     Log4JUtils.instance().prepareLogFile(Logger.getRootLogger());
    // }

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
            }
        }
        finally {
            if (br != null) {
                try { br.close(); } 
                catch (IOException e1) { e1.printStackTrace(); }
            }
        }
    }
}
