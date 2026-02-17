package rs.ac.bg.etf.pp1;

import java.util.HashMap;
import java.util.HashSet;
import java.util.ArrayList;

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

    int nVars = 0;

    private Struct currentEnum = null;
    private int currentEnumValue = 0;
    private HashMap<Integer, Boolean> enumValues = new HashMap<>();
    
    private Obj mainMethod = null;
    private Obj currentMethod = null;
    private boolean returnFound = false;

    private int currentNesting = 0;
    private int loopNesting = 0;
    private int switchNesting = 0;
    private HashMap<Integer, HashSet<Integer>> caseBranchValues = new HashMap<>();

    private ArrayList<Struct> methodCallArgs = new ArrayList<>();

    private boolean breakAppearedInCurrentNest = false;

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

    /** Returns true if the type is int or an enum (enums are int-compatible in expressions) */
    private boolean isIntCompatible(Struct type) {
        return type.equals(Tab.intType) || type.getKind() == Struct.Enum;
    }

    private String objNodeToString(Obj obj) {
        String kind = "";
        switch(obj.getKind()) {
            case Obj.Con: kind = "Con"; break;
            case Obj.Var: kind = "Var"; break;
            case Obj.Type: kind = "Type"; break;
            case Obj.Meth: kind = "Meth"; break;
            case Obj.Fld: kind = "Fld"; break;
            case Obj.Elem: kind = "Elem"; break;
            case Obj.Prog: kind = "Prog"; break;
        }
        return kind + " " + obj.getName() + ": " + structToString(obj.getType()) + ", " + obj.getAdr() + ", " + obj.getLevel();
    }

    private String structToString(Struct s) {
        if(s == null) return "null";
        switch(s.getKind()) {
            case Struct.None: return "notype";
            case Struct.Int: return "int";
            case Struct.Char: return "char";
            case Struct.Bool: return "bool";
            case Struct.Enum: return "Enum";
            case Struct.Array: return "Arr of " + structToString(s.getElemType());
            case Struct.Class: return "Class";
            default: return "unknown";
        }
    }

    @Override
    public void visit(ProgramName programName) {
        programNameNode = Tab.insert(Obj.Prog, programName.getI1(), Tab.noType);
        Tab.openScope();
    }

    @Override
    public void visit(Program program) {
        nVars = Tab.currentScope().getnVars();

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
            varObj = Tab.insert(Obj.Var, varDecl_arr.getI1(), new Struct(Struct.Array, currentType));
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
            methodName.obj = currentMethod = Tab.insert(Obj.Meth, methodName.getI1(), currentType);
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
        if(currentMethod.getType() != Tab.noType && !returnFound) {
            report_error("Method with non-void return type must have a return statement", methodDecl);
        }
            
        returnFound = false;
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
            type.struct = currentType = Tab.noType;
        } else if(typeObj.getKind() != Obj.Type) {
            report_error(type.getI1() + " is not a type", type);
            type.struct = currentType = Tab.noType;
        } else {
            type.struct = currentType = typeObj.getType();
        }
    }

    /* context conditions */

    /* designator */
    @Override
    public void visit(DesignatorName d_n) {
        Obj obj = Tab.find(d_n.getI1());
        if(obj == Tab.noObj) {
            report_error("Designator " + d_n.getI1() + " is not defined", d_n);
        }
        d_n.obj = obj;
    }

    @Override
    public void visit(DesignatorArrayName d_an) {
        // create new obj for the array
        Obj arrObj = Tab.find(d_an.getI1());
        if(arrObj == Tab.noObj) {
            report_error("Arr " + d_an.getI1() + " is not defined", d_an);
            d_an.obj = Tab.noObj;
        } else if(arrObj.getKind() != Obj.Var || arrObj.getType().getKind() != Struct.Array) {
            report_error(d_an.getI1() + " is not an array variable", d_an);
            d_an.obj = Tab.noObj;
        } else {
            d_an.obj = arrObj;
        }
    }


    @Override
    public void visit(Designator_ident d_ident) {
        Obj identObj = Tab.find(d_ident.getI1());
        if(identObj == Tab.noObj) {
            report_error("Designator " + d_ident.getI1() + " is not defined", d_ident);
            d_ident.obj = Tab.noObj;
        } else if(identObj.getKind() != Obj.Var && identObj.getKind() != Obj.Con && identObj.getKind() != Obj.Meth) {
            report_error("Designator " + d_ident.getI1() + " is not a variable, constant or method", d_ident);
            d_ident.obj = Tab.noObj;
        } 
        else {
            d_ident.obj = identObj;
            if(identObj.getKind() == Obj.Con) {
                report_info("Detected use of constant " + d_ident.getI1() + ", " + objNodeToString(identObj), d_ident);
            } else if(identObj.getKind() == Obj.Var) {
                if(identObj.getFpPos() > 0) {
                    report_info("Detected use of formal parameter " + d_ident.getI1() + ", " + objNodeToString(identObj), d_ident);
                } else if(identObj.getLevel() == 0) {
                    report_info("Detected use of global variable " + d_ident.getI1() + ", " + objNodeToString(identObj), d_ident);
                } else {
                    report_info("Detected use of local variable " + d_ident.getI1() + ", " + objNodeToString(identObj), d_ident);
                }
            }
        }
    }

    @Override
    public void visit(Designator_dot d_dot) { // either enum.const or arr.length; both return const int type
        
        String designatorName = d_dot.getDesignatorName().getI1();
        if(d_dot.getDesignatorDotSuffix() instanceof DesignatorDotSuffix_len) {
            // designator must be array variable
            Obj arrObj = Tab.find(designatorName);
            if(arrObj == Tab.noObj) {
                report_error("Designator " + designatorName + " is not an array variable", d_dot);
                d_dot.obj = Tab.noObj;
            } else {
                d_dot.obj = new Obj(Obj.Fld, designatorName + ".length", Tab.intType);
            }
        } else if(d_dot.getDesignatorDotSuffix() instanceof DesignatorDotSuffix_enum) {
            // designator must be enum type, and suffix must be defined enum value in that enum type
            Obj enumTypeObj = Tab.find(designatorName);
            if(enumTypeObj == Tab.noObj) {
                report_error("Enum type " + designatorName + " is not defined", d_dot);
                d_dot.obj = Tab.noObj;
            } else if(enumTypeObj.getKind() != Obj.Type || enumTypeObj.getType().getKind() != Struct.Enum) {
                report_error(designatorName + " is not an enum type", d_dot);
                d_dot.obj = Tab.noObj;
            } else {
                String enumValueName = ((DesignatorDotSuffix_enum)d_dot.getDesignatorDotSuffix()).getI1();
                Obj enumValueObj = enumTypeObj.getType().getMembersTable().searchKey(enumValueName);
                if(enumValueObj == null) {
                    report_error("Enum value " + ((DesignatorDotSuffix_enum)d_dot.getDesignatorDotSuffix()).getI1() + " is not defined in enum " + designatorName, d_dot);
                    d_dot.obj = Tab.noObj;
                } else {
                    // wrap with enum's Struct type so enum identity is preserved for assignment checks
                    d_dot.obj = new Obj(Obj.Con, enumValueObj.getName(), enumTypeObj.getType(), enumValueObj.getAdr(), 0);
                    report_info("Detected access to enum constant " + designatorName + "." + enumValueName + ", " + objNodeToString(d_dot.obj), d_dot);
                }
            }
        } else {
            report_error("Invalid designator suffix", d_dot);
            d_dot.obj = Tab.noObj;
        }
    }

    @Override
    public void visit(Designator_index da_index) {
        String designatorName = da_index.getDesignatorArrayName().getI1();
        // return the element type of the array if designator is an array and index is of int type, error otherwise
        Obj arrObj = Tab.find(designatorName);
        if(arrObj == Tab.noObj) {
            report_error("Array " + designatorName + " is not defined", da_index);
            da_index.obj = Tab.noObj;
        } else if(arrObj.getKind() != Obj.Var || arrObj.getType().getKind() != Struct.Array) {
            report_error(designatorName + " is not an array variable", da_index);
            da_index.obj = Tab.noObj;
        } else if(!isIntCompatible(da_index.getExpr().struct)) {
            report_error("Array index must be of int type", da_index);
            da_index.obj = Tab.noObj;
        } else {
            da_index.obj = new Obj(Obj.Elem, arrObj.getName() + "[$]", arrObj.getType().getElemType());
            report_info("Detected access to array element " + arrObj.getName() + "[], " + objNodeToString(da_index.obj), da_index);
        }
    }


    /* factor */

    @Override
    public void visit(FactorSub_designator fs_designator) {
        fs_designator.struct = fs_designator.getDesignator().obj.getType();
    }
    @Override
    public void visit(FactorSub_method fs_method) {
        if(fs_method.getDesignator().obj.getKind() != Obj.Meth) {
            report_error("Designator " + fs_method.getDesignator().obj.getName() + " is not a method", fs_method);
            fs_method.struct = Tab.noType;
        } else {
            report_info("Detected call of global function " + fs_method.getDesignator().obj.getName() + ", " + objNodeToString(fs_method.getDesignator().obj), fs_method);
        }

        fs_method.struct = fs_method.getDesignator().obj.getType();
        ArrayList<Struct> methodParamTypes = new ArrayList<>();

        if(("chr").equals(fs_method.getDesignator().obj.getName())) {
            methodParamTypes.add(Tab.intType);
        } else if(("ord").equals(fs_method.getDesignator().obj.getName())) {
            methodParamTypes.add(Tab.charType);
        } else if(("len").equals(fs_method.getDesignator().obj.getName())) {
            methodParamTypes.add(new Struct(Struct.Array, Tab.noType));
        } else {
            for(Obj param : fs_method.getDesignator().obj.getLocalSymbols()) {
                if(param.getKind() == Obj.Var && param.getLevel() == 1 && param.getFpPos() == 1) {
                    methodParamTypes.add(param.getType());
                }
            }
        }
        
        if(methodParamTypes.size() != methodCallArgs.size()) {
            // System.out.println("Expected " + methodParamTypes.size() + " arguments, but got " + methodCallArgs.size());
            report_error("Argument count mismatch in method call", fs_method);
            fs_method.struct = Tab.noType;
        } else {
            for(int i = 0; i < methodParamTypes.size(); i++) {
                // f(int x); x can be int or enum type
                // f(enum x); x can only be the same enum type
                // use isIntCompatible to allow enum types to be passed to int parameters, but not vice versa
                Struct expected = methodParamTypes.get(i);
                Struct actual = methodCallArgs.get(i);
                if(expected.getKind() == Struct.Enum) {
                    if(actual.getKind() != Struct.Enum || !actual.assignableTo(expected)) {
                        report_error("Type mismatch for argument " + (i+1) + " in method call", fs_method);
                    }
                } else if(expected.getKind() == Struct.Int && actual.getKind() == Struct.Enum) {
                    // allow passing enum value to int parameter
                    continue;
                }
                else if(!actual.assignableTo(expected)) {
                    report_error("Type mismatch for argument " + (i+1) + " in method call", fs_method);
                }
            }
        }
        
        methodCallArgs.clear();
    }
    @Override
    public void visit(FactorSub_char fs_char) {
        fs_char.struct = Tab.charType;
    }
    @Override
    public void visit(FactorSub_num fs_num) {
        fs_num.struct = Tab.intType;
    }
    @Override
    public void visit(FactorSub_bool fs_bool) {
        fs_bool.struct = boolType;
    }
    @Override
    public void visit(FactorSub_new_array fs_new_arr) {
        if(!fs_new_arr.getExpr().struct.equals(Tab.intType)) {
            report_error("Array size expression must be of int type", fs_new_arr);
            fs_new_arr.struct = Tab.noType;
        } else {
            fs_new_arr.struct = new Struct(Struct.Array, currentType);
        }
    }
    @Override
    public void visit(FactorSub_expr fs_expr) {
        fs_expr.struct = fs_expr.getExpr().struct;
    }
    @Override
    public void visit(Factor factor) {
        if(factor.getUnary() instanceof Unary_negative) {
            // check if factor sub is int-compatible (int or enum)
            if(isIntCompatible(factor.getFactorSub().struct)) {
                factor.struct = Tab.intType;
            } else {
                report_error("Unary minus can only be applied to int type", factor);
                factor.struct = Tab.noType;
            }
        } else {
            factor.struct = factor.getFactorSub().struct;
        }
    }


    /* factorList */
    @Override
    public void visit(FactorList_single fl_single) {
        fl_single.struct = fl_single.getFactor().struct;
    }
    @Override
    public void visit(FactorList_list fl_list) {
        if(isIntCompatible(fl_list.getFactor().struct) && 
           isIntCompatible(fl_list.getFactorList().struct)) {
            fl_list.struct = Tab.intType;
        } else {
            report_error("Incompatible types in mulop list", fl_list);
            fl_list.struct = Tab.noType;
        }
    }


    /* term */
    @Override
    public void visit(Term term) {
        if(term.getFactorList().struct.equals(Tab.noType)) {
            term.struct = Tab.noType;
        } else {
            term.struct = term.getFactorList().struct;
        }
    }


    /* termList */
    @Override
    public void visit(TermList_single tl_single) {
        tl_single.struct = tl_single.getTerm().struct;  
    }
    
    @Override
    public void visit(TermList_list tl_list) {
        // error already occured beneath, no need to report more errors
        if(tl_list.getTerm().struct.equals(Tab.noType) || tl_list.getTermList().struct.equals(Tab.noType)) {
            tl_list.struct = Tab.noType;
        } else if(isIntCompatible(tl_list.getTerm().struct) &&
                  isIntCompatible(tl_list.getTermList().struct)) {
            tl_list.struct = Tab.intType;  
        } else {
            report_error("Incompatible types in addop list", tl_list);
            tl_list.struct = Tab.noType;
        }
    }


    /* baseExpr */
    @Override
    public void visit(BaseExpr baseExpr) {
        baseExpr.struct = baseExpr.getTermList().struct;
    }


    // /* condFact */
    @Override
    public void visit(CondFact_expr cf_e) {
        cf_e.struct = cf_e.getBaseExpr().struct;
    }
    @Override
    public void visit(CondFact_relop cf_r) {
        Struct left = cf_r.getBaseExpr().struct;
        Struct right = cf_r.getBaseExpr1().struct;
        if(left.compatibleWith(right)) {
            if(left.isRefType() || right.isRefType()) {
                if(cf_r.getRelop() instanceof Relop_eq || cf_r.getRelop() instanceof Relop_neq) {
                    cf_r.struct = boolType;
                } else {
                    report_error("Only == and != operators are allowed for reference types", cf_r);
                    cf_r.struct = Tab.noType;
                }
            } else {
                cf_r.struct = boolType;
            }
        } else {
            report_error("Incompatible types in condition", cf_r);
            cf_r.struct = Tab.noType;
        }
    }

    /* condTerm */
    @Override
    public void visit(CondTerm ct) {
        if(ct.getCondTermTail() instanceof CondTermTail_and) {
            ct.struct = boolType;            
        } else {
            ct.struct = ct.getCondFact().struct;
        }
    }


    /* Condition */
    @Override
    public void visit(Condition cond) {
        if(cond.getConditionTail() instanceof ConditionTail_or) {
            cond.struct = boolType;            
        } else {
            cond.struct = cond.getCondTerm().struct;
        }
    }


    /* Expr */
    @Override
    public void visit(Expr_base expr_base) {
        expr_base.struct = expr_base.getBaseExpr().struct;
    }
    @Override
    public void visit(Expr_cond expr_cond) {
        expr_cond.struct = expr_cond.getTernaryCondition().struct;
    }


    /* Ternary */
    @Override
    public void visit(TernaryCondition ternaryCondition) {
        Struct left = ternaryCondition.getExpr().struct;
        Struct right = ternaryCondition.getExpr1().struct;
        if(ternaryCondition.getCondition().struct == null || 
          !ternaryCondition.getCondition().struct.equals(boolType)) {
            report_error("Condition in ternary operator must be of bool type", ternaryCondition);
        }
        if(!left.equals(right)) {
            report_error("Incompatible types in ternary operator", ternaryCondition);
            ternaryCondition.struct = Tab.noType;
        } else {
            ternaryCondition.struct = left;
        }
    }


    /*  Designator statements */
    @Override
    public void visit(DesignatorStatement_assign ds_assign) {
        if(ds_assign.getDesignator().obj.getKind() != Obj.Var &&
           ds_assign.getDesignator().obj.getKind() != Obj.Elem) {
            report_error("Left-hand side of assignment must be a variable or array element", ds_assign);
        } 
        else if(ds_assign.getDesignator().obj.getType().getKind() == Struct.Enum) {
            if(ds_assign.getExpr().struct.getKind() != Struct.Enum ||
               !ds_assign.getExpr().struct.assignableTo(ds_assign.getDesignator().obj.getType())) {
                report_error("Type mismatch in assignment to enum variable", ds_assign);
            }
        }
        else if(!ds_assign.getExpr().struct.assignableTo(ds_assign.getDesignator().obj.getType())) {
            report_error("Type mismatch in assignment", ds_assign);
        }
    }
    @Override
    public void visit(DesignatorStatement_inc ds_inc) {
        if(ds_inc.getDesignator().obj.getKind() != Obj.Var &&
           ds_inc.getDesignator().obj.getKind() != Obj.Elem) {
            report_error("Operand of ++ must be a variable or array element", ds_inc);
        } else if(!ds_inc.getDesignator().obj.getType().equals(Tab.intType)) {
            report_error("Operand of ++ must be of int type", ds_inc);
        }
    }
    @Override
    public void visit(DesignatorStatement_dec ds_dec) {
        if(ds_dec.getDesignator().obj.getKind() != Obj.Var &&
           ds_dec.getDesignator().obj.getKind() != Obj.Elem) {
            report_error("Operand of -- must be a variable or array element", ds_dec);
        } else if(!ds_dec.getDesignator().obj.getType().equals(Tab.intType)) {
            report_error("Operand of -- must be of int type", ds_dec);
        }
    }
    @Override
    public void visit(DesignatorStatement_func_noargs ds_func_noargs) {
        if(ds_func_noargs.getDesignator().obj.getKind() != Obj.Meth) {
            report_error("Designator " + ds_func_noargs.getDesignator().obj.getName() + " is not a method", ds_func_noargs);
        } else {
            report_info("Detected call of global function " + ds_func_noargs.getDesignator().obj.getName() + ", " + objNodeToString(ds_func_noargs.getDesignator().obj), ds_func_noargs);
        }
    }
    @Override
    public void visit(DesignatorStatement_func_args ds_func_args) {
        if(ds_func_args.getDesignator().obj.getKind() != Obj.Meth) {
            report_error("Designator " + ds_func_args.getDesignator().obj.getName() + " is not a method", ds_func_args);
        } else {
            report_info("Detected call of global function " + ds_func_args.getDesignator().obj.getName() + ", " + objNodeToString(ds_func_args.getDesignator().obj), ds_func_args);
        }
        // check if args are the same type as method parameters
        // check if called method is len, ord or chr, and based on that create the list of expected parameter
        ArrayList<Struct> methodParamTypes = new ArrayList<>();
        if(("chr").equals(ds_func_args.getDesignator().obj.getName())) {
            methodParamTypes.add(Tab.intType);
        } else if(("ord").equals(ds_func_args.getDesignator().obj.getName())) {
            methodParamTypes.add(Tab.charType);
        } else if(("len").equals(ds_func_args.getDesignator().obj.getName())) {
            methodParamTypes.add(new Struct(Struct.Array, Tab.noType));
        } else {
            for(Obj param : ds_func_args.getDesignator().obj.getLocalSymbols()) {
                if(param.getKind() == Obj.Var && param.getLevel() == 1 && param.getFpPos() == 1) {
                    methodParamTypes.add(param.getType());
                }
            }
        }
        if(methodParamTypes.size() != methodCallArgs.size()) {
            // System.out.println("Expected " + methodParamTypes.size() + " arguments, but got " + methodCallArgs.size());
            report_error("Argument count mismatch in method call", ds_func_args);
        } else {
            for(int i = 0; i < methodParamTypes.size(); i++) {
                // f(int x); x can be int or enum type
                // f(enum x); x can only be the same enum type
                // use isIntCompatible to allow enum types to be passed to int parameters, but not vice versa
                Struct expected = methodParamTypes.get(i);
                Struct actual = methodCallArgs.get(i);
                if(expected.getKind() == Struct.Enum) {
                    if(actual.getKind() != Struct.Enum || !actual.assignableTo(expected)) {
                        report_error("Type mismatch for argument " + (i+1) + " in method call", ds_func_args);
                    }
                } else if(expected.getKind() == Struct.Int && actual.getKind() == Struct.Enum) {
                    // allow passing enum value to int parameter
                    continue;
                }
                else if(!actual.assignableTo(expected)) {
                    report_error("Type mismatch for argument " + (i+1) + " in method call", ds_func_args);
                }
            }
        }

        methodCallArgs.clear();
    }


    /* Statements */

    @Override
    public void visit(Statement_read st_r) {
        if(st_r.getDesignator().obj.getKind() != Obj.Var &&
           st_r.getDesignator().obj.getKind() != Obj.Elem) {
            report_error("Operand of read must be a variable or array element", st_r);
        } else if(!isIntCompatible(st_r.getDesignator().obj.getType()) &&
                  !st_r.getDesignator().obj.getType().equals(Tab.charType) &&
                  !st_r.getDesignator().obj.getType().equals(boolType)) {
            report_error("Operand of read must be of int, char or bool type", st_r);
        }
    }
    @Override
    public void visit(Statement_print_1 st_p_1) {
        if(!isIntCompatible(st_p_1.getExpr().struct) &&
           !st_p_1.getExpr().struct.equals(Tab.charType) &&
           !st_p_1.getExpr().struct.equals(boolType)) {
            report_error("Operand of print must be of int, char or bool type", st_p_1);
        }
    }
    @Override
    public void visit(Statement_print_2 st_p_2) {
        if(!isIntCompatible(st_p_2.getExpr().struct) &&
           !st_p_2.getExpr().struct.equals(Tab.charType) &&
           !st_p_2.getExpr().struct.equals(boolType)) {
            report_error("Operand of print must be of int, char or bool type", st_p_2);
        }
    }
    @Override
    public void visit(Statement_return_1 st_r) {
        if(currentMethod == null) {
            report_error("Return statement is not inside a method", st_r);
        } else if(currentMethod.getType() != Tab.noType) {
            report_error("Return statement without expression in method with non-void return type", st_r);
        } else {
            returnFound = true;
        }
    }
    @Override
    public void visit(Statement_return_2 st_r) {
        // int can hold enum values, but not vice versa; for other types, types must match exactly
        if(currentMethod == null) {
            report_error("Return statement is not inside a method", st_r);
        } else if(currentMethod.getType() == Tab.noType) {
            report_error("Return statement with expression in method with void return type", st_r);
        } 
        else if(currentMethod.getType().getKind() == Struct.Int && st_r.getExpr().struct.getKind() == Struct.Enum) {
            returnFound = true;
        }
        else if(!st_r.getExpr().struct.assignableTo(currentMethod.getType())) {
            report_error("Type mismatch in return statement", st_r);
        } else {
            returnFound = true;
        }
    }

    

    @Override
    public void visit(Statement_continue st_c) {
        if(loopNesting == 0) {
            report_error("Continue statement is not inside a loop", st_c);
        }
    }
    @Override 
    public void visit(Statement_break st_b) {
        // System.out.println("CURRENT NESTING: " + currentNesting);
        if(currentNesting == 0) {
            report_error("Break statement is not inside a loop or switch statement", st_b);
        } else {
            currentNesting--;
            breakAppearedInCurrentNest = true;
            // System.out.println("CURRENT NESTING: (break)" + (currentNesting + 1) + "->" + currentNesting);
        }
    }

    @Override
    public void visit(For f){
        currentNesting++;
        loopNesting++;
        // System.out.println("CURRENT NESTING (for): " + currentNesting);
    }

    @Override
    public void visit(Statement_for sf){
        if(!breakAppearedInCurrentNest) {
            currentNesting--;
            loopNesting--;
        }
        breakAppearedInCurrentNest = false;
        // System.out.println("CURRENT NESTING: (st_f)" + currentNesting);
    }

    @Override
    public void visit(ForSecondPart_cond fsp_c) {
        // condition must be of bool type, report error otherwise
        if(!fsp_c.getCondition().struct.equals(boolType)) {
            report_error("Condition in for statement must be of bool type", fsp_c);
        }
    }

    @Override
    public void visit(Statement_if_else st_if_else) {
        // if condition is not of bool type, report error
        if(!st_if_else.getCondition().struct.equals(boolType)) {
            report_error("Condition in if statement must be of bool type", st_if_else);
        }
    }

    /* switch */
    @Override
    public void visit(Switch s) {
        caseBranchValues.put(++switchNesting, new HashSet<>());
        // System.out.println("CURRENT NESTING (switch): " + currentNesting);
    }
    @Override
    public void visit(Statement_switch ss) {
        // Expr must be int-compatible, report error otherwise
        if(!isIntCompatible(ss.getExpr().struct)) {
            report_error("Expression in switch statement must be int-compatible", ss);
        }
        caseBranchValues.remove(switchNesting--);
    }

    @Override
    public void visit(Case case1) {
        currentNesting++;
        // System.out.println("CURRENT NESTING (case): " + currentNesting);
        // each case branch must have unique numeric value
        int caseValue = case1.getN1();
        if(caseBranchValues.get(switchNesting).contains(caseValue)) {
            report_error("Duplicate case value " + caseValue + " in switch statement", case1);
        } else {
            caseBranchValues.get(switchNesting).add(caseValue);
        }
    }

    @Override
    public void visit(CaseStatementList csl) {
        if(!breakAppearedInCurrentNest) {
            currentNesting--;
        }
        breakAppearedInCurrentNest = false;
    }

    @Override
    public void visit(ActPars_single ap_s) {
        methodCallArgs.add(ap_s.getExpr().struct);
    }
    @Override
    public void visit(ActPars_list ap_l) {
        methodCallArgs.add(ap_l.getExpr().struct);
    }
}
