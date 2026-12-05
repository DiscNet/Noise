package com.discnet.noise;

import java.util.Locale;

/** Single source of truth for storage, ranges, formatting and neutral values. */
final class AdjustmentSpec {
    static final String[] CATEGORIES={"Luz","Cor","Detalhes","Efeitos","Dither","ASCII","Ferramentas"};
    static final String[] NAMES={"Saturação","Vibração","Exposição","Contraste","Realces","Brancos","Pretos","Ruído","Matiz","Intensidade","Glow","Desvio RGB","Fade","Tons quentes","Poeira","Vinheta","Aberração cromática","Névoa","Nitidez","Realce de bordas","Níveis","Posição X","Posição Y","Tamanho do padrão","Densidade","Ondulação","Intensidade","Espaçamento","Espessura","Centro X","Centro Y","Desgaste","Intensidade","Frequência","Suavidade","Curvatura","Vinheta CRT","Tom do fósforo","Intensidade","Faixas","Deslocamento","Falhas","Estática","Monocromia","Densidade","Contraste","Brilho","Limiar","Espaçamento","Tamanho","Brilho","Sombras","Temperatura","Tonalidade","Granulação","Tamanho do grão","Aspereza","Limiar do glow","Raio do glow","Textura","HDR","Detalhes HDR","Redução de ruído","Preservar bordas","Opacidade da mesclagem","Textura de filme","Cores de filme","Halation","Vazamento de luz","Tamanho do pixel","Intensidade do padrão","Sombras profundas","Ponto dos meios-tons","Luzes fortes","Matriz Bayer","Colunas da matriz","Tamanho do LED","Halo luminoso","LEDs apagados","Intensidade luminosa","Profundidade do preto","Espaçamento da retícula","Cobertura","Forma"};
    static final int COUNT=NAMES.length;
    static final int SPOTI=3, LED=4, HALFTONE=5;
    static final int[] SPOTI_PARAMS={69,70,71,72,73,74};
    static final int[] LED_PARAMS={75,76,77,78,79,80};
    static final int[] HALFTONE_PARAMS={81,82,83};
    private static final float[] PRINT_DEFAULTS={0.20000000f,0.66666667f,0.26666667f,0.50909091f,0.73333333f,0.50000000f,0.44444444f,0.39130435f,0.43333333f,0.23333333f,0.35000000f,0.20000000f,0.17241379f,0.63636364f,0.00000000f};
    static int paletteMax(int method){return method==LED?5:method==SPOTI?3:method==HALFTONE?4:2;}
    static void choosePrint(EditorDocument d,int method){
        d.ditherMethod=method;d.ditherPalette=0;
        if(method>=SPOTI){
            d.values[9]=1f;d.disabled[9]=false;
            // Do not reset existing photo edits or the user's saved effect controls.
        }else if(method>0)d.values[9]=Math.min(1,d.values[9]);
    }
    static final int[][] BASIC={{2,50,3,4,51,5,6,60,61,64},{0,1,52,53,8,13},{18,7,62,63,54,55,56,59,19,14,65,66,67,68}};
    static final String[] EFFECTS={"Vinheta","Fade","Glow","Cromática","CRT","Glitch","Anéis","Névoa"};
    static final int[][] EFFECT_PARAMS={{15},{12},{10,57,58},{16,11},{32,33,34,35,36,37},{38,39,40,41,42,43},{26,27,28,29,30,31},{17}};
    static boolean signed(int i){return i<9||i==50||i==51||i==52||i==53;}
    static boolean extended(int i){return i==9||i==10||(i>=12&&i<=15)||i==17||i==18||i==19||i==26||i==32||i==38||i==54||i==59;}
    static float min(int i){return signed(i)?-1:0;}
    static float max(int i){return extended(i)?2:1;}
    static float neutral(int i){
        if(i>=69)return PRINT_DEFAULTS[i-69];
        if(i>=20&&i<26)return EditState.DITHER_DEFAULTS[i-20];
        if(i>=26&&i<44)return EditState.ART_DEFAULTS[i-26];
        if(i>=44&&i<50)return EditState.ASCII_DEFAULTS[i-44];
        if(i==55||i==56)return .4f;
        if(i==57)return .45f;
        if(i==58)return .15f;
        if(i==63)return .55f;
        if(i==64)return 1f;
        return 0;
    }
    static float clamp(int i,float n){return Float.isFinite(n)?Math.max(min(i),Math.min(max(i),n)):neutral(i);}
    private static final float[] PRINT_MIN={1f,0f,0f,0.2f,0.55f,0f,40f,0.15f,0f,0f,0.5f,0f,3f,0.3f,0f},PRINT_MAX={16f,1.5f,0.45f,0.75f,1f,2f,220f,0.38f,1.5f,0.15f,2.5f,0.45f,32f,1.4f,2f};
    static float printValue(int id,float n){int i=id-69;return PRINT_MIN[i]+n*(PRINT_MAX[i]-PRINT_MIN[i]);}
    static float display(int i,float n){
        if(i>=69)return printValue(i,n);
        if(i==2)return n*3;
        if(i==8)return n*180;
        if(i==44)return 24+86*n;
        if(i==20)return 3+8*n;
        if(i==55)return 1+7*n;
        if(i==58)return 1+23*n;
        return n*100;
    }
    static float fromDisplay(int i,float n){
        if(i>=69)return clamp(i,(n-PRINT_MIN[i-69])/(PRINT_MAX[i-69]-PRINT_MIN[i-69]));
        if(i==2)return clamp(i,n/3);
        if(i==8)return clamp(i,n/180);
        if(i==44)return clamp(i,(n-24)/86);
        if(i==20)return clamp(i,(n-3)/8);
        if(i==55)return clamp(i,(n-1)/7);
        if(i==58)return clamp(i,(n-1)/23);
        return clamp(i,n/100);
    }
    static String unit(int i){if(i>=69)return i==69||i==81?" px":i==75?" col":"";return i==2?" EV":i==8?"°":i==44?" col":i==55||i==58?" px":i==20?" níveis":"%";}
    static String format(int i,float n){
        if(i==74)return new String[]{"2 × 2","4 × 4","8 × 8"}[Math.round(display(i,n))];
        if(i==83)return new String[]{"Círculos","Quadrados","Linhas"}[Math.round(display(i,n))];
        return String.format(Locale.getDefault(),i==2||i>=70&&i<=80&&i!=75||i==82?"%.2f%s":"%.0f%s",display(i,n),unit(i));
    }
    private AdjustmentSpec(){}
}
