package ua.kpi.telephone.stats;

/** Регресійний аналіз методом найменших квадратів: b = (X'X)^-1 X'y. */
public final class Regression {

    /** Коефіцієнти рівняння регресії та індекс кореляції. */
    public record Result(double[] coefficients, double correlation) {
        public double predict(double[] row) {
            double sum = 0;
            for (int k = 0; k < row.length; k++) {
                sum += coefficients[k] * row[k];
            }
            return sum;
        }
    }

    private Regression() {
    }

    /**
     * @param x матриця значень функцій факторів, перший стовпець складається з одиниць
     * @param y значення відгуку моделі
     */
    public static Result fit(double[][] x, double[] y) {
        int n = y.length;
        int m = x[0].length;
        // система нормальних рівнянь (X'X) b = X'y, розширена матриця
        double[][] a = new double[m][m + 1];
        for (int i = 0; i < n; i++) {
            for (int r = 0; r < m; r++) {
                for (int c = 0; c < m; c++) {
                    a[r][c] += x[i][r] * x[i][c];
                }
                a[r][m] += x[i][r] * y[i];
            }
        }
        // метод Гаусса - Жордана; матриця X'X додатно визначена
        for (int p = 0; p < m; p++) {
            for (int r = 0; r < m; r++) {
                if (r != p) {
                    double factor = a[r][p] / a[p][p];
                    for (int c = p; c <= m; c++) {
                        a[r][c] -= factor * a[p][c];
                    }
                }
            }
        }
        double[] b = new double[m];
        for (int r = 0; r < m; r++) {
            b[r] = a[r][m] / a[r][r];
        }
        double mean = 0;
        for (double value : y) {
            mean += value / n;
        }
        Result result = new Result(b, 0);
        double residual = 0;
        double total = 0;
        for (int i = 0; i < n; i++) {
            double error = y[i] - result.predict(x[i]);
            residual += error * error;
            total += (y[i] - mean) * (y[i] - mean);
        }
        return new Result(b, Math.sqrt(1 - residual / total));
    }
}
