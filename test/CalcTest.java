import pl.leki.zapas.*;

public class CalcTest {
    static void eq(double a, double b) { if (Math.abs(a - b) > 1e-9) throw new AssertionError(a + " != " + b); }
    public static void main(String[] x) {
        Book b = new Book();
        Med m = b.fromV1("A", 4, 1, 28, 94, 100, 7, 100);
        eq(b.daysLeft(m, 100), 23);
        b.roll(100); eq(m.stock, 94);
        Book.Entry e = b.day(100, 100).get(0);
        b.setStatus(100, e, Book.TAKEN, 100); eq(m.stock, 90); eq(b.runOut(m, 100), 123);
        b.setStatus(100, e, Book.SKIPPED, 100); eq(m.stock, 94);
        b.setStatus(100, e, Book.TAKEN, 100);
        b.roll(103); eq(m.stock, 82);              // 100 wzięte, 101 i 102 automatycznie
        b.roll(103); eq(m.stock, 82);
        Book.Entry p = b.day(101, 103).get(0); eq(p.status, Book.AUTO);
        b.setStatus(101, p, Book.SKIPPED, 103); eq(m.stock, 86);
        b.setStatus(101, p, Book.TAKEN, 103); eq(m.stock, 82);

        Med t = b.fromV1("B", 1, 2, 10, 10, 104, 7, 103);   // co 2 dni, od jutra
        eq(t.first, 104); eq(b.daysLeft(t, 103), 21);
        eq(b.day(103, 103).size(), 1); eq(b.day(104, 103).size(), 2);

        Med two = new Med();
        two.id = b.nextId(); two.stock = 5; two.start = two.first = two.rolled = 200;
        two.doses.add(new Med.Dose(1, 480, 2)); two.doses.add(new Med.Dose(2, 1200, 2));
        b.meds.add(two);
        eq(b.runOut(two, 200), 201);
        Med old = b.fromV1("C", 2, 1, 30, 60, 90, 7, 100);  // stare dane sprzed 10 dni
        eq(old.stock, 40);
        eq(Repeats.delay(0, 2, 30, 10), 30); eq(Repeats.delay(1, 2, 30, 10), 10); eq(Repeats.delay(2, 2, 30, 10), -1);
        eq(Repeats.quiet(0, 0, 420) ? 1 : 0, 1); eq(Repeats.quiet(420, 0, 420) ? 1 : 0, 0);
        eq(Repeats.quiet(1400, 1320, 360) ? 1 : 0, 1); eq(Repeats.quiet(720, 1320, 360) ? 1 : 0, 0);
        System.out.println("OK");
    }
}
