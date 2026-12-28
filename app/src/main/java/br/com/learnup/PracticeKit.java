package br.com.learnup;

import android.content.Context;

import java.io.IOException;
import java.io.OutputStream;

final class PracticeKit {
    static final String FILE_NAME = "LearnUp-Pratica-de-Operacoes.xlsx";
    static final String MIME_TYPE = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";

    record Exercise(String title, String tab, String[] steps, String answer) {}

    static Exercise forLesson(String lesson) {
        return switch (lesson) {
            case "excel" -> new Exercise("Totais com taxa fixa", "Fórmulas", new String[]{
                "Confira como a primeira linha multiplica quantidade por preço unitário.",
                "Copie as fórmulas de E9:G9 até a linha 12. A referência à taxa em C5 deve continuar fixa.",
                "Compare o total com a taxa de 8%. Depois mude C5 para 0% e confira de novo."
            }, "Os subtotais somam R$ 470,00. Com 8% de taxa, o total é R$ 507,60. Com taxa zero, volta a R$ 470,00.");
            case "sap" -> new Exercise("Reconciliar os lotes do SAP", "SAP", new String[]{
                "Confira os quatro registros das exportações A e B. Os identificadores são texto e preservam os zeros à esquerda.",
                "Use a coluna Pedido para encontrar a linha repetida. Confira se o valor dos dois registros coincide.",
                "Calcule o total contando uma linha por pedido. Compare o resultado com a contagem da origem."
            }, "O pedido 000124 aparece nos dois lotes com R$ 85,00. O total bruto é R$ 430,00. Após retirar a repetição, são 3 pedidos e R$ 345,00.");
            case "api" -> new Exercise("Conferir as duas páginas da API", "API", new String[]{
                "Importe a tabela PedidosAPI no Power Query do Excel ou do Power BI.",
                "Filtre a página 1 e confira a contagem de pedidos e a soma dos valores.",
                "Remova o filtro e compare com os resultados de todas as páginas."
            }, "A primeira página tem 2 pedidos e R$ 205,00. As duas páginas têm 4 pedidos e R$ 470,00. Ignorar a segunda página deixa R$ 265,00 de fora.");
            default -> null;
        };
    }

    static void copyWorkbook(Context context, OutputStream destination) throws IOException {
        try (var input = context.getAssets().open("practice/" + FILE_NAME)) {
            byte[] buffer = new byte[8192];
            int length;
            while ((length = input.read(buffer)) != -1) {
                destination.write(buffer, 0, length);
            }
        }
    }

    private PracticeKit() {}
}
