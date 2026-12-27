package com.nstut.firstworks;
import com.nstut.firstworks.content.workshop.ThermalModel;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class ThermalModelTest {
    @Test void heatingIsGradualAndBounded() {
        assertEquals(30,ThermalModel.approach(20,800,10));
        assertEquals(800,ThermalModel.approach(799,800,10));
        assertEquals(800,ThermalModel.approach(1150,800,10));
    }
    @Test void highDemandWaitsForSufficientAir() {
        var air = new com.nstut.firstworks.Airflow.Tank();
        air.set(1);
        assertEquals(false, air.canSupply(60));
        air.consume(60);
        assertEquals(1, air.amount);
        air.set(3);
        assertEquals(true, air.canSupply(60));
        air.consume(60);
        assertEquals(0, air.amount);
    }
    @Test void coolingAndWorkWindowUseTemperature() {
        assertEquals(1082,ThermalModel.cool(1100,20,0.9),0.001);
        assertEquals(20,ThermalModel.cool(100,1000,0.9),0.001);
        assertEquals(34,ThermalModel.workableSeconds(1100,500,0.9));
        assertEquals(0,ThermalModel.workableSeconds(499,500,0.9));
    }
}
