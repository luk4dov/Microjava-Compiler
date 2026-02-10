package rs.ac.bg.etf.pp1;

import java.util.Stack;
import java.util.HashMap;

import rs.ac.bg.etf.pp1.ast.*;
import rs.etf.pp1.mj.runtime.*;
import rs.etf.pp1.symboltable.*;
import rs.etf.pp1.symboltable.concepts.Obj;

public class CodeGenerator extends VisitorAdaptor {
    
    private int mainPc;

    public int getMainPc() {
        return mainPc;
    }

    @Override
    public void visit(MethodName methodName) {
        if (methodName.getI1().equalsIgnoreCase("main")) {
            mainPc = Code.pc;
        }
        methodName.obj.setAdr(Code.pc);
        
        Code.put(Code.enter);
        Code.put(methodName.obj.getLevel()); // num of formal parameters
        Code.put(methodName.obj.getLocalSymbols().size()); // num of formal parameters and local variables
    }

    @Override
    public void visit(MethodDecl methodDecl) {
        Code.put(Code.exit);
        Code.put(Code.return_);
    }


    /* factor sub */
    @Override
    public void visit(FactorSub_designator fs_des) {
        Code.load(fs_des.getDesignator().obj);
    }
    @Override
    public void visit(FactorSub_method fs_meth) {
        String name = fs_meth.getDesignator().obj.getName();
        if("ord".equals(name) || "chr".equals(name)) {
            // ord and chr are identity functions — value is already on the stack
            return;
        } else if("len".equals(name)) {
            Code.put(Code.arraylength);
            return;
        }
        int offset = fs_meth.getDesignator().obj.getAdr() - Code.pc;
        Code.put(Code.call);
        Code.put2(offset);
    }

    @Override
    public void visit(FactorSub_num fs_num) {
        Code.loadConst(fs_num.getN1());
    }
    @Override
    public void visit(FactorSub_char fs_char) {
        Code.loadConst(fs_char.getC1());
    }
    @Override
    public void visit(FactorSub_bool fs_bool) {
        Code.loadConst(fs_bool.getB1());
    }
    @Override
    public void visit(DesignatorArrayName des_arr_name) {
        Code.load(des_arr_name.obj);
    }
    @Override
    public void visit(FactorSub_new_array fs_arr) {
        Code.put(Code.newarray);
        if(fs_arr.getType().struct.equals(Tab.charType)) {
            Code.put(0);
        } else {
            Code.put(1);
        }
    }

    /* addop */
    @Override
    public void visit(TermList_list tl_l) {
        if(tl_l.getAddop() instanceof Addop_plus) {
            Code.put(Code.add);
        } else if(tl_l.getAddop() instanceof Addop_minus) {
            Code.put(Code.sub);
        }
    }
    /* mulop */
    @Override
    public void visit(FactorList_list fl_l) {
        if(fl_l.getMulop() instanceof Mulop_mul) {
            Code.put(Code.mul);
        } else if(fl_l.getMulop() instanceof Mulop_div) {
            Code.put(Code.div);
        } else if(fl_l.getMulop() instanceof Mulop_mod) {
            Code.put(Code.rem);
        }
    }

    /* factor */
    @Override
    public void visit(Factor f) {
        if(f.getUnary() instanceof Unary_negative) {
            Code.put(Code.neg);
        }
    }
    

    /* Statements */
    
    /* designator statement */
    @Override
    public void visit(DesignatorStatement_assign ds_a) {
        Code.store(ds_a.getDesignator().obj);
    }

    /* method call */
    @Override
    public void visit(DesignatorStatement_func_noargs ds_f_na) {
        String name = ds_f_na.getDesignator().obj.getName();
        if("ord".equals(name) || "chr".equals(name) || "len".equals(name)) {
            // built-in methods should not be called as statements without args
            return;
        }
        int offset = ds_f_na.getDesignator().obj.getAdr() - Code.pc;
        Code.put(Code.call);
        Code.put2(offset);

        if(ds_f_na.getDesignator().obj.getType() != Tab.noType) {
            // clear stack from unused return value
            Code.put(Code.pop);
        }
    }
    @Override
    public void visit(DesignatorStatement_func_args ds_f_a) {
        String name = ds_f_a.getDesignator().obj.getName();
        if("ord".equals(name) || "chr".equals(name)) {
            // identity — result already on stack, pop it since used as statement
            Code.put(Code.pop);
            return;
        } else if("len".equals(name)) {
            Code.put(Code.arraylength);
            // pop result since used as statement
            Code.put(Code.pop);
            return;
        }
        int offset = ds_f_a.getDesignator().obj.getAdr() - Code.pc;
        Code.put(Code.call);
        Code.put2(offset);

        if(ds_f_a.getDesignator().obj.getType() != Tab.noType) {
            // clear stack from unused return value
            Code.put(Code.pop);
        }
    }

    /* inc/dec */
    @Override
    public void visit(DesignatorStatement_inc ds_i) {
        if(ds_i.getDesignator().obj.getKind() == Obj.Elem) {
            Code.put(Code.dup2);
        }
        Code.load(ds_i.getDesignator().obj);
        Code.loadConst(1);
        Code.put(Code.add);
        Code.store(ds_i.getDesignator().obj);
    }
    @Override
    public void visit(DesignatorStatement_dec ds_d) {
        if(ds_d.getDesignator().obj.getKind() == Obj.Elem) {
            Code.put(Code.dup2);
        }
        Code.load(ds_d.getDesignator().obj);
        Code.loadConst(1);
        Code.put(Code.sub);
        Code.store(ds_d.getDesignator().obj);
    }

    /* return statement */
    @Override
    public void visit(Statement_return_1 sr) {
        Code.put(Code.exit);
        Code.put(Code.return_);
    }
    @Override
    public void visit(Statement_return_2 sr) {
        Code.put(Code.exit);
        Code.put(Code.return_);
    }

    /* read statement */
    @Override
    public void visit(Statement_read sr) {
        if(sr.getDesignator().obj.getType().equals(Tab.charType)) {
            Code.put(Code.bread);
        } else {
            Code.put(Code.read);
        }
        Code.store(sr.getDesignator().obj);
    }

    /* print statements */
    @Override
    public void visit(Statement_print_1 sp_1) {
        Code.loadConst(0);
        if(sp_1.getExpr().struct.equals(Tab.charType)) {
            Code.put(Code.bprint);
        } else {
            Code.put(Code.print);
        }
    }
    @Override
    public void visit(Statement_print_2 sp_2) {
        Code.loadConst(sp_2.getN2());
        if(sp_2.getExpr().struct.equals(Tab.charType)) {
            Code.put(Code.bprint);
        } else {
            Code.put(Code.print);
        }
    }

    private int relop(Relop relop) {
        if(relop instanceof Relop_neq) {
            return Code.ne;
        } else if(relop instanceof Relop_lt) {
            return Code.lt;
        } else if(relop instanceof Relop_gt) {
            return Code.gt;
        } else if(relop instanceof Relop_le) {
            return Code.le;
        } else if(relop instanceof Relop_ge) {
            return Code.ge;
        }
        return Code.eq;
    }

    private int condNestingLevel = 0;
    private HashMap<Integer, Stack<Integer>> skipCondFactMap = new HashMap<>();
    private HashMap<Integer, Stack<Integer>> takeCondFactMap = new HashMap<>();
    private HashMap<Integer, Integer> jmpCondFalseMap = new HashMap<>();
    private HashMap<Integer, Integer> jmpCondTrueMap = new HashMap<>();

    @Override
    public void visit(If ifNode) {
        condNestingLevel++;
        skipCondFactMap.put(condNestingLevel, new Stack<>());
        takeCondFactMap.put(condNestingLevel, new Stack<>());
    }

    /* condition expressions, used by if, for and switch */
    @Override
    public void visit(CondFact_expr cf_expr) {
        // if ( expr ) => if expr == 0 jump to else branch
        Code.loadConst(0);
        Code.putFalseJump(Code.ne, 0);
        skipCondFactMap.get(condNestingLevel).push(Code.pc - 2);
    }
    @Override
    public void visit(CondFact_relop cf_relop) {
        // if ( expr relop expr ) => if !(expr relop expr) jump to else branch
        Code.putFalseJump(relop(cf_relop.getRelop()), 0);
        skipCondFactMap.get(condNestingLevel).push(Code.pc - 2);
    }

    @Override
    public void visit(CondTerm ct) {
        // if we ended up here, it means that all previous CondFacts in the same CondTerm were true, 
        // so we can skip the rest of the Condition and jump to then branch
        
        Code.putJump(0);
        takeCondFactMap.get(condNestingLevel).push(Code.pc - 2);
        
        // this is also dest address if some of previous CondFact was false
        // this is permanent order because pc will be incremented after putJump(0),
        // and then fixup will set correct address, on instruction right after putJump
        while(!skipCondFactMap.get(condNestingLevel).isEmpty()) {
            Code.fixup(skipCondFactMap.get(condNestingLevel).pop());
        }
    }

    @Override
    public void visit(Condition cond) {
        // if we ended up here, it means that all previous CondTerms in the same Condition were false, 
        // so we have to jump to condNotSatisfiedBranch
        Code.putJump(0);
        jmpCondFalseMap.put(condNestingLevel, Code.pc - 2);
        
        // this is also dest address if some of previous CondTerm was true,
        // so we have to fixup all condFacts that were true
        // this is permanent order because pc will be incremented after putJump(0),
        // and then fixup will set correct address, on instruction right after putJump

        while(!takeCondFactMap.get(condNestingLevel).isEmpty()) {
            Code.fixup(takeCondFactMap.get(condNestingLevel).pop());
        }
    }
    @Override
    public void visit(ElseBranch_e eb) {
        Code.fixup(jmpCondFalseMap.get(condNestingLevel));
    }
    @Override
    public void visit(Else e) {
        // if else branch exists, we have to jump if we've taken then branch
        // we also have to remember this address to fixup it after else branch
        Code.putJump(0);
        jmpCondTrueMap.put(condNestingLevel, Code.pc - 2);
        Code.fixup(jmpCondFalseMap.get(condNestingLevel));
    }
    @Override
    public void visit(ElseBranch_else eb_else) {
        // fixup instruction that jump over else branch
        Code.fixup(jmpCondTrueMap.get(condNestingLevel));
    }

    @Override
    public void visit(Statement_if_else s_if_else) {
        skipCondFactMap.remove(condNestingLevel);
        takeCondFactMap.remove(condNestingLevel--);
    }

    /* for loop */

    private HashMap<Integer, Integer> forCondStartAddrMap = new HashMap<>();
    private HashMap<Integer, Integer> forDS2StartAddrMap = new HashMap<>();
    private Stack<Integer> continueTargetStack = new Stack<>();
    private Stack<Stack<Integer>> breakJmpStack = new Stack<>();

    @Override
    public void visit(For f) {
        condNestingLevel++;
        skipCondFactMap.put(condNestingLevel, new Stack<>());
        takeCondFactMap.put(condNestingLevel, new Stack<>());
        breakJmpStack.push(new Stack<>());
    }

    @Override
    public void visit(ForFirstPart_ds ffp_ds) {
        // after DS1 is generated, Code.pc is the beginning of condition code
        forCondStartAddrMap.put(condNestingLevel, Code.pc);
    }
    @Override
    public void visit(ForFirstPart_e ffp_e) {
        // no DS1, but Code.pc is still the beginning of condition code
        forCondStartAddrMap.put(condNestingLevel, Code.pc);
    }

    @Override
    public void visit(ForSecondPart_cond fsp_cond) {
        // emit jump to statementStart (skip DS2 on entry), will be patched in ForThirdPart
        Code.putJump(0);
        jmpCondTrueMap.put(condNestingLevel, Code.pc - 2);
        // pc is now ds2Start, remember it to jump back after statement block
        forDS2StartAddrMap.put(condNestingLevel, Code.pc);
        continueTargetStack.push(Code.pc);
    }
    @Override
    public void visit(ForSecondPart_e fsp_e) {
        // no condition = infinite loop, no condition jumps needed
        // emit jump to statementStart (skip DS2 on entry), will be patched in ForThirdPart
        Code.putJump(0);
        jmpCondTrueMap.put(condNestingLevel, Code.pc - 2);
        // pc is now ds2Start
        forDS2StartAddrMap.put(condNestingLevel, Code.pc);
        continueTargetStack.push(Code.pc);
    }
    
    @Override
    public void visit(ForThirdPart_ds ftp_ds) {
        // jump back to condition start (known address)
        Code.putJump(forCondStartAddrMap.get(condNestingLevel));
        // pc is now statementStart — patch the jump from ForSecondPart 
        // when condition was satisfied to jump here
        Code.fixup(jmpCondTrueMap.get(condNestingLevel));
    }
    @Override
    public void visit(ForThirdPart_e ftp_e) {
        // no DS2, but still jump back to condition start
        Code.putJump(forCondStartAddrMap.get(condNestingLevel));
        // pc is now statementStart — patch the jump from ForSecondPart
        Code.fixup(jmpCondTrueMap.get(condNestingLevel));
    }

    @Override
    public void visit(Statement_for s_for) {
        // always jump back to DS2
        Code.putJump(forDS2StartAddrMap.get(condNestingLevel));
        // pc is now at the end of for, so condition that was false should jump here
        if(jmpCondFalseMap.containsKey(condNestingLevel)) {
            Code.fixup(jmpCondFalseMap.get(condNestingLevel));
            jmpCondFalseMap.remove(condNestingLevel);
        }
        // fixup all break jumps to jump here (end of for)
        Stack<Integer> breaks = breakJmpStack.pop();
        while(!breaks.isEmpty()) {
            Code.fixup(breaks.pop());
        }
        continueTargetStack.pop();
        // cleanup
        skipCondFactMap.remove(condNestingLevel);
        takeCondFactMap.remove(condNestingLevel);
        forCondStartAddrMap.remove(condNestingLevel);
        forDS2StartAddrMap.remove(condNestingLevel);
        condNestingLevel--;
    }
    
    /* continue */
    @Override
    public void visit(Statement_continue s_cont) {
        // jump to DS2 start (update step) — use stack, not condNestingLevel
        Code.putJump(continueTargetStack.peek());
    }
    
    /* break */
    @Override
    public void visit(Statement_break s_break) {
        // jump to end of for — address unknown, will be patched in Statement_for
        Code.putJump(0);
        breakJmpStack.peek().push(Code.pc - 2);
    }

    /* switch statement */

    private int caseComparisonFailedAddr = -1;
    private int caseFallThrough = -1;

    @Override
    public void visit(Switch sw) {
        condNestingLevel++;
        // breaks will have effect on switch, not for loops (if they exist around the switch)
        breakJmpStack.push(new Stack<>());
    }

    @Override
    public void visit(Case c) {
        // there was unsatisfied case before, patch it to jump here
        if(caseComparisonFailedAddr != -1) {
            Code.fixup(caseComparisonFailedAddr);
            caseComparisonFailedAddr = -1;
        }

        Code.put(Code.dup);
        Code.loadConst(c.getN1());
        Code.putFalseJump(Code.eq, 0);
        caseComparisonFailedAddr = Code.pc - 2;

        if(caseFallThrough != -1) {
            Code.fixup(caseFallThrough);
            caseFallThrough = -1;
        }
    }
    @Override
    public void visit(CaseList_list cs_l) {
        // no break found, so we have to create fall-through
        Code.putJump(0);
        caseFallThrough = Code.pc - 2;
    }
    @Override
    public void visit(Statement_switch s_switch) {
        if(caseComparisonFailedAddr != -1) {
            // no case matched, jump to end of switch
            Code.fixup(caseComparisonFailedAddr);
            caseComparisonFailedAddr = -1;
        }
        if(caseFallThrough != -1) {
            // last case has fall-through to default, but default doesn't exist, so jump to end of switch
            Code.fixup(caseFallThrough);
            caseFallThrough = -1;
        }
        // fixup all break jumps to jump here (end of switch)
        Stack<Integer> breaks = breakJmpStack.pop();
        while(!breaks.isEmpty()) {
            Code.fixup(breaks.pop());
        }
        // cleanup
        // remove expression from top of the stack
        Code.put(Code.pop);
        condNestingLevel--;
    }
}
