import assert from 'node:assert/strict';
import fs from 'node:fs/promises';
import { join } from 'node:path';
import { Workbook, SpreadsheetFile } from '@oai/artifact-tool';

const directory = process.argv[2];
const workbook = Workbook.create();
const formulas = workbook.worksheets.add('Fórmulas');
const sap = workbook.worksheets.add('SAP');
const api = workbook.worksheets.add('API');
const ink = '#132E28';
const pine = '#265845';
const rule = '#DCE5DA';
const mint = '#E5F2E8';
const amber = '#FFF2CB';
const note = '#435E54';
const typeface = 'Helvetica Neue';
const money = '"R$ "#,##0.00';

function base(sheet, title, last, widths) {
  sheet.showGridLines = false;
  sheet.getRange(`A1:${last}16`).format.font = {name:typeface,size:10,color:ink};
  sheet.getRange(`A1:${last}16`).format.verticalAlignment = 'center';
  sheet.getRange('A:A').format.columnWidth = 2.83203125;
  Object.entries(widths).forEach(([col,width])=>sheet.getRange(`${col}:${col}`).format.columnWidth=width);
  sheet.getRange('B2:B3').values = [[title],[sheet.name]];
  sheet.getRange('B2').format.font = {name:typeface,size:14,bold:true,color:ink};
  sheet.getRange(`B2:${last}2`).format.borders = {bottom:{style:'thin',color:rule}};
  sheet.getRange('B2').format.rowHeight = 21;
  sheet.getRange('B3').format.font = {name:typeface,size:10,italic:true,color:note};
}

function headers(sheet, range, labels) {
  const heading=sheet.getRange(range);
  heading.values=[labels];
  heading.format.fill=pine;
  heading.format.font={name:typeface,size:10,bold:true,color:'#FFFFFF'};
  heading.format.horizontalAlignment='center';
  heading.format.rowHeight=14;
  heading.format.borders={insideVertical:{style:'thin',color:'#FFFFFF'}};
}

function instructions(sheet, lines) {
  for (const [row,label,body] of lines) {
    sheet.getRange(`B${row}:C${row}`).values=[[label,body]];
    sheet.getRange(`B${row}`).format.font={name:typeface,size:10,bold:true,color:pine};
    sheet.getRange(`B${row}`).format.rowHeight=17;
  }
}

base(formulas,'Totais com taxa fixa','G',{B:28,C:13,D:16,E:16,F:16,G:16});
formulas.getRange('B5:C5').values=[['Taxa de exercício',0.08]];
formulas.getRange('C5').setNumberFormat('0%');
formulas.getRange('C5').format.fill=amber;
instructions(formulas,[[6,'Complete o exercício','Copie as fórmulas de E9:G9 até a linha 12. Depois, altere a taxa em C5.']]);
headers(formulas,'B8:G8',['Pedido','Quantidade','Preço unitário','Subtotal','Taxa (R$)','Total']);
formulas.getRange('B9:B12').setNumberFormat('@');
formulas.getRange('B9:D12').values=[['00101',3,40],['00102',2,42.5],['00103',4,35],['00104',5,25]];
formulas.getRange('D9:G12').setNumberFormat(money);
formulas.getRange('C9:G12').format.horizontalAlignment='right';
formulas.getRange('B9:G12').format.rowHeight=14;
formulas.getRange('E9:G9').formulas=[['=C9*D9','=E9*$C$5','=E9+F9']];
formulas.getRange('E9:G9').format.fill=mint;
formulas.getRange('E10:G12').format.fill=amber;
formulas.getRange('B14').values=[['Total após preencher 4 linhas']];
formulas.getRange('G14').formulas=[['=IF(COUNT(G9:G12)=4,SUM(G9:G12),"")']];
formulas.getRange('G14').setNumberFormat(money);
formulas.getRange('B14:G14').format.borders={top:{style:'thin',color:rule}};
formulas.getRange('B14:G14').format.font={name:typeface,size:10,bold:true,color:ink};
formulas.getRange('B14:G14').format.rowHeight=14;

base(sap,'Conferência de pedidos do SAP','F',{B:29,C:16,D:17,E:19,F:24});
instructions(sap,[
 [5,'Contagem na origem','3 pedidos no relatório consolidado do SAP'],
 [6,'Conferência','Compare os lotes pela coluna Pedido. Preserve os zeros à esquerda.']
]);
headers(sap,'B8:E8',['Exportação','Pedido','Valor (R$)','Conferência']);
sap.getRange('C9:C12').setNumberFormat('@');
sap.getRange('B9:D12').values=[['A','000123',120],['A','000124',85],['B','000124',85],['B','000125',140]];
sap.getRange('E9:E12').formulas=Array.from({length:4},(_,i)=>[`=IF(COUNTIF($C$9:C${i+9},C${i+9})>1,"Repetido","Manter")`]);
sap.getRange('D9:D12').setNumberFormat(money);
sap.getRange('D9:D12').format.horizontalAlignment='right';
sap.getRange('B9:E12').format.rowHeight=14;
sap.getRange('E9:E12').conditionalFormats.addCustom('E9="Repetido"',{
  fill:'#FCECE3',font:{color:'#8C3826',bold:true},
});
sap.getRange('B14').values=[['Total bruto']];
sap.getRange('D14').formulas=[['=SUM(D9:D12)']];
sap.getRange('D14').setNumberFormat(money);
sap.getRange('B14:E14').format.borders={top:{style:'thin',color:rule}};

base(api,'Pedidos por página da API','F',{B:27,C:17,D:19,E:18,F:18});
instructions(api,[
 [5,'Importe PedidosAPI','Use a tabela PedidosAPI como fonte Excel no Power Query.'],
 [6,'Conferência','Compare o total da página 1 com o total após juntar as duas páginas.']
]);
api.getRange('C9:C12').setNumberFormat('@');
api.getRange('B8:E12').values=[
 ['Página','Pedido','Status','Valor (R$)'],
 [1,'PED-101','Aberto',120],
 [1,'PED-102','Concluído',85],
 [2,'PED-103','Aberto',140],
 [2,'PED-104','Concluído',125],
];
const table=api.tables.add('B8:E12',true,'PedidosAPI');
table.style='TableStyleLight1';
headers(api,'B8:E8',['Página','Pedido','Status','Valor (R$)']);
api.getRange('B8:E12').format.rowHeight=14;
api.getRange('B8:E8').format.horizontalAlignment='center';
api.getRange('E9:E12').setNumberFormat(money);
api.getRange('E9:E12').format.horizontalAlignment='right';

workbook.recalculate();
assert.equal(formulas.getRange('G9').values[0][0],129.6);
assert.equal(sap.getRange('E11').values[0][0],'Repetido');
assert.equal(sap.getRange('D14').values[0][0],430);
assert.equal(sap.getRange('C9').values[0][0],'000123');
for (let row=10;row<=12;row++){
  formulas.getRange(`E${row}:G${row}`).formulas=[[`=C${row}*D${row}`,`=E${row}*$C$5`,`=E${row}+F${row}`]];
}
workbook.recalculate();
assert.ok(Math.abs(formulas.getRange('G14').values[0][0] - 507.6) < 1e-9);
formulas.getRange('C5').values=[[0]];
workbook.recalculate();
assert.equal(formulas.getRange('G14').values[0][0],470);
formulas.getRange('C5').values=[[0.08]];
formulas.getRange('E10:G12').clear({applyTo:'contents'});
workbook.recalculate();

const errors=await workbook.inspect({kind:'match',searchTerm:'#REF!|#DIV/0!|#VALUE!|#NAME\\?|#N/A|#NUM!|#NULL!|#SPILL!|#CALC!',options:{useRegex:true,maxResults:15},summary:'erros'});
console.log(errors.ndjson);
await fs.mkdir(directory,{recursive:true});
for (const sheet of workbook.worksheets.items) {
  const preview=await workbook.render({sheetName:sheet.name,range:'A1:G15',scale:1,format:'png'});
  await fs.writeFile(join(directory,`prévia-${sheet.name}.png`),new Uint8Array(await preview.arrayBuffer()));
}
const file=await SpreadsheetFile.exportXlsx(workbook);
await file.save(join(directory,'LearnUp-Pratica-de-Operacoes.xlsx'));
