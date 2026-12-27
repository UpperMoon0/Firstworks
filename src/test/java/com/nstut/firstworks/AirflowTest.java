package com.nstut.firstworks;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class AirflowTest {
    @Test void externalConsumerCanEmptyBellowsThroughPipe() {
        var grid = new Airflow.Grid();
        grid.pipes.add(new Airflow.Tank());
        assertTrue(grid.pump(new Airflow.Tank(), 0, 20, 250, 500, 100, 250));
        var port = new Airflow.Port(100, () -> grid);
        assertEquals(100, port.transfer(false, 200, null));
        assertEquals(250, grid.stored());
        assertEquals(0, port.transfer(true, 100, null));
        for (int n : new int[]{100, 100, 50, 0}) {
            assertEquals(n, port.stored());
            assertEquals(n, port.transfer(false, 200, Airflow.Tank::set));
        }
        assertEquals(0, grid.stored());
    }

    @Test void branchesAndOverflowConserveEveryStroke() {
        var grid = new Airflow.Grid();
        var a = new Airflow.Tank();
        var b = new Airflow.Tank();
        var source = new Airflow.Tank();
        var pipe = new Airflow.Tank();
        grid.sinks.add(a);
        grid.sinks.add(b);
        grid.pipes.add(pipe);
        for (int i = 1; i <= 5; i++) {
            assertTrue(grid.pump(source, i * 20, 20, 250, 500, 100, 250));
            assertFalse(grid.pump(source, i * 20, 20, 250, 500, 100, 250));
            assertEquals(Math.min(1100, i * 250), grid.stored() + a.amount + b.amount);
            assertEquals(a.amount, b.amount);
        }
        assertFalse(grid.pump(source, 200, 20, 250, 500, 100, 250));
        grid.pipes.clear();
        grid.sources.clear();
        a.amount = 0;
        grid.distribute(210, 100, 250);
        assertEquals(0, a.amount);
        grid.pipes.add(pipe);
        grid.distribute(220, 100, 250);
        assertEquals(100, a.amount);
        assertEquals(500, source.amount);
    }

    @Test void fractionalConsumptionSurvivesReload() {
        var tank = new Airflow.Tank();
        tank.amount = 250;
        for (int rate : new int[]{4, 6, 10}) {
            for (int i = 0; i < 20; i++) {
                tank.consume(rate);
                var next = new Airflow.Tank();
                next.restore(tank.amount, tank.fraction, 250);
                tank = next;
            }
        }
        assertEquals(230, tank.amount);
        assertEquals(0, tank.fraction);
        assertEquals(0, Airflow.demand(799, 800, 1150, 4, 6, 10));
        assertEquals(4, Airflow.demand(800, 800, 1150, 4, 6, 10));
        assertEquals(6, Airflow.demand(950, 800, 1150, 4, 6, 10));
        assertEquals(10, Airflow.demand(1050, 800, 1150, 4, 6, 10));
        assertEquals(18, Airflow.seconds(800, 1150, 1));
    }

    @Test void traversalIsBoundedAndSimulationIsReadOnly() {
        var grid = Airflow.scan(new Airflow.Access<Integer>() {
            public Integer next(Integer p, int side) { return p * 6 + side + 1; }
            public Airflow.Tank pipe(Integer p) { return new Airflow.Tank(); }
            public Airflow.Tank source(Integer p, Integer target) { return null; }
            public Airflow.Tank sink(Integer p) { return null; }
            public int demand(Integer p) { return 0; }
        }, 0);
        assertEquals(256, grid.pipes.size());
        var port = new Airflow.Port(true, true, 100, () -> grid.pipes);
        assertEquals(25600, port.transfer(true, Integer.MAX_VALUE, null));
        assertEquals(0, port.stored());
        assertEquals(333, port.transfer(true, 333, Airflow.Tank::set));
        assertEquals(333, port.transfer(false, 555, null));
        assertEquals(333, port.transfer(false, 555, Airflow.Tank::set));
        assertEquals(0, port.stored());
    }
}
