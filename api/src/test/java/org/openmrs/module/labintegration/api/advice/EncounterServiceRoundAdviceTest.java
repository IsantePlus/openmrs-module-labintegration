package org.openmrs.module.labintegration.api.advice;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.junit.Before;
import org.junit.Test;
import org.openmrs.CareSetting;
import org.openmrs.Concept;
import org.openmrs.ConceptClass;
import org.openmrs.Encounter;
import org.openmrs.Obs;
import org.openmrs.Order;
import org.openmrs.Patient;
import org.openmrs.Provider;
import org.openmrs.TestOrder;

public class EncounterServiceRoundAdviceTest {
	
	private static final int ORDERED_TESTS_CONCEPT_ID = 1271;
	
	private Encounter encounter;
	
	private Patient patient;
	
	private Provider provider;
	
	private CareSetting careSetting;
	
	private Concept ferritin;
	
	private Concept cd4;
	
	private Concept factorEight;
	
	@Before
	public void setUp() {
		patient = new Patient(31);
		provider = new Provider(1);
		careSetting = new CareSetting();
		encounter = new Encounter();
		encounter.setPatient(patient);
		ferritin = testConcept(161511);
		cd4 = testConcept(5497);
		factorEight = testConcept(163428);
	}
	
	@Test
	public void isFirstSave_shouldBeTrueForAnEncounterNotSavedYet() {
		assertTrue(EncounterServiceRoundAdvice.isFirstSave(encounter));
	}
	
	@Test
	public void isFirstSave_shouldBeFalseWhenASavedEncounterIsEdited() {
		encounter.setEncounterId(229);
		
		assertFalse(EncounterServiceRoundAdvice.isFirstSave(encounter));
	}
	
	@Test
	public void orderTickedTests_shouldOrderEveryTickedTest() {
		tick(ferritin, cd4, factorEight);
		
		List<TestOrder> created = EncounterServiceRoundAdvice.orderTickedTests(encounter, provider, careSetting);
		
		assertEquals(3, created.size());
		assertEquals(concepts(ferritin, cd4, factorEight), orderedConcepts(encounter.getOrders()));
		for (TestOrder order : created) {
			assertSame(encounter, order.getEncounter());
			assertSame(patient, order.getPatient());
			assertSame(provider, order.getOrderer());
			assertSame(careSetting, order.getCareSetting());
		}
	}
	
	@Test
	public void orderTickedTests_shouldOrderATestTickedInTwoFieldsOnce() {
		tick(ferritin, ferritin);
		
		List<TestOrder> created = EncounterServiceRoundAdvice.orderTickedTests(encounter, provider, careSetting);
		
		assertEquals(1, created.size());
		assertEquals(1, encounter.getOrders().size());
	}
	
	@Test
	public void orderTickedTests_shouldKeepOrdersTheEncounterAlreadyHolds() {
		TestOrder existing = new TestOrder();
		existing.setConcept(ferritin);
		encounter.addOrder(existing);
		tick(ferritin, cd4);
		
		List<TestOrder> created = EncounterServiceRoundAdvice.orderTickedTests(encounter, provider, careSetting);
		
		assertEquals(1, created.size());
		assertSame(cd4, created.get(0).getConcept());
		assertEquals(2, encounter.getOrders().size());
		assertTrue(encounter.getOrders().contains(existing));
	}
	
	@Test
	public void orderTickedTests_shouldIgnoreCodedAnswersThatAreNotTests() {
		Concept notATest = new Concept(1065);
		ConceptClass misc = new ConceptClass();
		misc.setName("Misc");
		notATest.setConceptClass(misc);
		tick(ferritin, notATest);
		
		List<TestOrder> created = EncounterServiceRoundAdvice.orderTickedTests(encounter, provider, careSetting);
		
		assertEquals(1, created.size());
		assertSame(ferritin, created.get(0).getConcept());
	}
	
	private void tick(Concept... tests) {
		for (Concept test : tests) {
			Obs obs = new Obs();
			obs.setConcept(new Concept(ORDERED_TESTS_CONCEPT_ID));
			obs.setValueCoded(test);
			encounter.addObs(obs);
		}
	}
	
	private static Concept testConcept(int conceptId) {
		Concept concept = new Concept(conceptId);
		ConceptClass testClass = new ConceptClass();
		testClass.setName("Test");
		concept.setConceptClass(testClass);
		return concept;
	}
	
	private static Set<Concept> concepts(Concept... concepts) {
		Set<Concept> set = new HashSet<Concept>();
		for (Concept concept : concepts) {
			set.add(concept);
		}
		return set;
	}
	
	private static Set<Concept> orderedConcepts(Set<Order> orders) {
		Set<Concept> set = new HashSet<Concept>();
		for (Order order : orders) {
			set.add(order.getConcept());
		}
		return set;
	}
}
