public class MultiplicationTable {
    public static void main(String[] args) {
        // 调用递归方法，从第 1 行开始打印
        printTable(1);
    }

    /**
     * 递归打印 99 乘法表
     * @param i 当前要打印的行数（1~9）
     */
    private static void printTable(int i) {
        // 递归终止条件：超过 9 行就停止
        if (i > 9) {
            return;
        }

        // 打印第 i 行的所有列
        printRow(i, 1);

        // 递归：打印下一行
        printTable(i + 1);
    }

    /**
     * 递归打印 第 i 行 的每一列
     * @param i 行数
     * @param j 列数
     */
    private static void printRow(int i, int j) {
        // 终止条件：列数 > 行数就停止（保证 j ≤ i）
        if (j > i) {
            System.out.println(); // 换行
            return;
        }

        // 打印一个乘法式子（\t 是制表符，对齐更美观）
        System.out.print(j + "×" + i + "=" + (i * j) + "\t");

        // 递归打印下一列
        printRow(i, j + 1);
    }
}