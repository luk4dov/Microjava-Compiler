package rs.ac.bg.etf.pp1;

import java.util.HashMap;

import rs.ac.bg.etf.pp1.ast.*;
import rs.etf.pp1.symboltable.Tab;
import rs.etf.pp1.symboltable.concepts.Obj;
import rs.etf.pp1.symboltable.concepts.Struct;

public class SemanticAnalyzer extends VisitorAdaptor {
    private Struct boolType = Tab.find("bool").getType();
    
    private boolean errorDetected = false;
    private Obj programNameNode = null;
    private Struct currentType = null;
    private int constant = 0;
    private Struct constantType = null;

    private Struct currentEnum = null;
    private int currentEnumValue = 0;
    private HashMap<Integer, Boolean> enumValues = new HashMap<>();
    
    private Obj mainMethod = null;
    private Obj currentMethod = null;
    
    

    public boolean isErrorDetected() {
        return errorDetected;
    }

    public void report_error(String message, SyntaxNode info) {
        errorDetected = true;
        StringBuilder errorMsg = new StringBuilder(message);

        int line = (info == null) ? 0 : info.getLine();
        if (line != 0) {
            errorMsg.append("; error at line ").append(line).append(".");
        }
        // log.info(errorMsg.toString());
        System.err.println(errorMsg.toString());
    }

    public void report_info(String message, SyntaxNode info) {
        StringBuilder infoMsg = new StringBuilder(message);

        int line = (info == null) ? 0 : info.getLine();
        if (line != 0) {
            infoMsg.append(" at line ").append(line);
        }
        // log.info(infoMsg.toString());
        System.out.println(infoMsg.toString());
    }

    @Override
    public void visit(ProgramName programName) {
        programNameNode = Tab.insert(Obj.Prog, programName.getI1(), Tab.noType);
        Tab.openScope();
    }

    @Override
    public void visit(Program program) {
        Tab.chainLocalSymbols(programNameNode);
        Tab.closeScope();
        programNameNode = null;

        if(mainMethod == null || mainMethod.getLevel() > 0) {
            report_error("Main method is not (properly) defined", program);
        }
    }


    /* Const declaration */

    @Override
    public void visit(ConstDecl constDecl) {
        Obj conObj = Tab.find(constDecl.getI1()); 
        if(conObj != Tab.noObj) {
            report_error("Constant " + constDecl.getI1() + " is already defined", constDecl);            
        } else if(!constantType.assignableTo(currentType)) {
            report_error("Type mismatch for constant " + constDecl.getI1(), constDecl);
        }
        else {
            conObj = Tab.insert(Obj.Con, constDecl.getI1(), currentType);
            conObj.setAdr(constant);
        }
    }

    @Override
    public void visit(ConstInitVal_num civ_num) {
        constant = civ_num.getN1();
        constantType = Tab.intType;
    }
    @Override
    public void visit(ConstInitVal_char civ_char) {
        constant = civ_char.getC1();
        constantType = Tab.charType;
    }
    @Override
    public void visit(ConstInitVal_bool civ_bool) {
        constant = civ_bool.getB1();
        constantType = boolType;
    }
   

    /* global var declaration */
    
    @Override
    public void visit(VarDecl_ident varDecl_ident) {
        Obj varObj = null;
        if(currentMethod == null)
            varObj = Tab.find(varDecl_ident.getI1()); 
        else
            varObj = Tab.currentScope().findSymbol(varDecl_ident.getI1());
        
        if(varObj == null || varObj == Tab.noObj) {
            varObj = Tab.insert(Obj.Var, varDecl_ident.getI1(), currentType);
        } else {
            report_error("Variable " + varDecl_ident.getI1() + " is already defined", varDecl_ident);            
        }
    }

    @Override
    public void visit(VarDecl_arr varDecl_arr) {
        Obj varObj = null;
        if(currentMethod == null)
            varObj = Tab.find(varDecl_arr.getI1()); 
        else
            varObj = Tab.currentScope().findSymbol(varDecl_arr.getI1());
        
        if(varObj == null || varObj == Tab.noObj) {
            Struct type = new Struct(Struct.Array, currentType);
            varObj = Tab.insert(Obj.Var, varDecl_arr.getI1(), type);
        } else {
            report_error("Variable " + varDecl_arr.getI1() + " is already defined", varDecl_arr);
        }
    }

    /* enum declaration */

    @Override 
    public void visit(EnumDeclList enumDeclList) {
        if(currentEnum != null) {
            Tab.chainLocalSymbols(currentEnum);
            Tab.closeScope();
            currentEnum = null;
            currentEnumValue = 0;
            enumValues.clear();
        }
    }

    @Override
    public void visit(EnumIdent enumIdent) {
        Obj enumObj = Tab.find(enumIdent.getI1());
        if(enumObj != Tab.noObj) {
            report_error("Enum " + enumIdent.getI1() + " is already defined", enumIdent);            
        } else {
            currentEnum = new Struct(Struct.Enum);
            Tab.insert(Obj.Type, enumIdent.getI1(), currentEnum);
            Tab.openScope();
        }
    }

    @Override
    public void visit(EnumDecl_ident enumDecl_ident) {
        if(currentEnum == null) {
            report_error("Enum value defined outside of enum declaration", enumDecl_ident);
        } else {
            Obj enumValueObj = Tab.currentScope().findSymbol(enumDecl_ident.getI1());
            if(enumValueObj != null && enumValueObj != Tab.noObj) {
                report_error("Enum value " + enumDecl_ident.getI1() + " is already defined in this enum", enumDecl_ident);
            }
            else {
                enumValueObj = Tab.insert(Obj.Con, enumDecl_ident.getI1(), Tab.intType);
                enumValueObj.setAdr(currentEnumValue++);
                // enumValueObj.setLevel(2);
                enumValues.put(enumValueObj.getAdr(), true);
            }
        }
    }

    @Override
    public void visit(EnumDecl_value enumDecl_value) {
        if(currentEnum == null) {
            report_error("Enum value defined outside of enum declaration", enumDecl_value);
        } else {
            Obj enumValueObj = Tab.currentScope().findSymbol(enumDecl_value.getI1());
            if(enumValueObj != null && enumValueObj != Tab.noObj) {
                report_error("Enum value " + enumDecl_value.getI1() + " is already defined in this enum", enumDecl_value);
            }
            else {
                if (enumValues.get(enumDecl_value.getN3()) != null && enumValues.get(enumDecl_value.getN3()) == true) {
                    report_error("Enum value " + enumDecl_value.getN3() + " is already assigned to another enum constant", enumDecl_value);
                } else {
                    enumValueObj = Tab.insert(Obj.Con, enumDecl_value.getI1(), Tab.intType);
                    enumValueObj.setAdr(enumDecl_value.getN3());
                    // enumValueObj.setLevel(2);
                    enumValues.put(enumDecl_value.getN3(), true);
                    currentEnumValue = (currentEnumValue > enumDecl_value.getN3()) ? currentEnumValue : enumDecl_value.getN3() + 1;
                }
            }
        }   
    }


    /* method declaration */

    @Override
    public void visit(ReturnType_void rt_void) {
        currentType = Tab.noType;
    }
    // @Override
    // public void visit(ReturnType_type rt_type) {
         
    // }

    @Override
    public void visit(MethodName methodName) {
        if(Tab.find(methodName.getI1()) != Tab.noObj) {
            report_error("Method " + methodName.getI1() + " is already defined", methodName);
        } else {
            currentMethod = Tab.insert(Obj.Meth, methodName.getI1(), currentType);
            Tab.openScope();
            
            if(methodName.getI1().equalsIgnoreCase("main")) {
                if (Tab.noType != currentType) {
                    report_error("Main method must have void return type", methodName);
                } else {
                    mainMethod = currentMethod;
                }
            }
        }
    }
    
    @Override
    public void visit(MethodDecl methodDecl) {
        Tab.chainLocalSymbols(currentMethod);
        Tab.closeScope();
        currentMethod = null;
    }

    @Override
    public void visit(FormPar_ident fp_ident) {
        Obj fpObj = null;
        if(currentMethod == null)
            report_error("Form parameter is defined outside of a method", fp_ident);
        else
            fpObj = Tab.currentScope().findSymbol(fp_ident.getI2());
        
        if(fpObj == null || fpObj == Tab.noObj) {
            fpObj = Tab.insert(Obj.Var, fp_ident.getI2(), currentType);
            fpObj.setFpPos(1);
            currentMethod.setLevel(currentMethod.getLevel() + 1);
        } else {
            report_error("Formal parameter " + fp_ident.getI2() + " is already defined", fp_ident);            
        }
    }

    @Override
    public void visit(FormPar_arr fp_arr) {
        Obj fpObj = null;
        if(currentMethod == null)
            report_error("Form parameter is defined outside of a method", fp_arr);
        else
            fpObj = Tab.currentScope().findSymbol(fp_arr.getI2());
        
        if(fpObj == null || fpObj == Tab.noObj) {
            Struct type = new Struct(Struct.Array, currentType);
            fpObj = Tab.insert(Obj.Var, fp_arr.getI2(), type);
            fpObj.setFpPos(1);
            currentMethod.setLevel(currentMethod.getLevel() + 1);
        } else {
            report_error("Variable " + fp_arr.getI2() + " is already defined", fp_arr);
        }
    }

    @Override
    public void visit(Type type) {
        Obj typeObj = Tab.find(type.getI1());
        if(typeObj == Tab.noObj) {
            report_error("Type " + type.getI1() + " is not defined", type);
            currentType = Tab.noType;
        } else if(typeObj.getKind() != Obj.Type) {
            report_error(type.getI1() + " is not a type", type);
            currentType = Tab.noType;
        } else {
            currentType = typeObj.getType();
        }
    }
}
