import pl.leki.zapas.Med;

public class CalcTest {
    static void eq(double a, double b) { if (Math.abs(a - b) > 1e-9) throw new AssertionError(a + " != " + b); }
    public static void main(String[] x) {
        Med m = new Med();                       // 3*28 + 10, 4 dziennie
        m.dose = 4; m.stock = 94; m.next = 100;
        eq(m.daysLeft(100), 23);
        m.roll(100); eq(m.stock, 94);            // dzisiejsza jeszcze nie odjęta
        m.roll(103); eq(m.stock, 82); eq(m.next, 103);
        m.roll(103); eq(m.stock, 82);            // bez podwójnego liczenia
        Med e = new Med();                       // 10 szt. co 2 dni
        e.interval = 2; e.stock = 10; e.next = 100;
        eq(e.daysLeft(100), 20);
        e.roll(101); eq(e.stock, 9); eq(e.next, 102);
        e.roll(102); eq(e.stock, 9);
        e.roll(1000); eq(e.stock, 0);
        Med d = new Med(); d.interval = 0; d.stock = 5; d.alert = 5;
        d.roll(500); eq(d.stock, 5);
        if (!d.low(500)) throw new AssertionError("low");
        System.out.println("OK");
    }
}
