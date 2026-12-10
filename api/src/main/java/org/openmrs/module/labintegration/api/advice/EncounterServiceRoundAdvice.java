package org.openmrs.module.labintegration.api.advice;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import org.aopalliance.aop.Advice;
import org.aopalliance.intercept.MethodInterceptor;
import org.aopalliance.intercept.MethodInvocation;
import org.openmrs.CareSetting;
import org.openmrs.Concept;
import org.openmrs.Encounter;
import org.openmrs.EncounterProvider;
import org.openmrs.Obs;
import org.openmrs.Order;
import org.openmrs.Provider;
import org.openmrs.TestOrder;
import org.openmrs.api.context.Context;
import org.openmrs.module.labintegration.LabIntegrationConfig;
import org.springframework.aop.Advisor;
import org.springframework.aop.support.StaticMethodMatcherPointcutAdvisor;
import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;

public class EncounterServiceRoundAdvice extends StaticMethodMatcherPointcutAdvisor implements Advisor {
	
	private static final String TEST_CLASS = "Test";
	
	private static final String LAB_FORM_NAME = "Analyse de Laboratoire";
	
	private static final Integer DESTINATION_CONCEPT_ID = 160632;
	
	private static final String OPENELIS_DESTINATION = "OpenELIS";
	
	private Log log = LogFactory.getLog(this.getClass());
	
	@Override
	public Advice getAdvice() {
		return new EncounterAdvice();
	}
	
	private class EncounterAdvice implements MethodInterceptor {
		
		@Override
		public Object invoke(MethodInvocation methodInvocation) throws Throwable {
			
			log.info("Round Advice for Method name :" + methodInvocation.getMethod().getName());
			Object[] args = methodInvocation.getArguments();
			if (!(args[0] instanceof Encounter)) {
				return methodInvocation.proceed();
			}
			
			Encounter encounter = (Encounter) args[0];
			log.debug("captured encounter " + encounter.getUuid());
			if (encounter.getForm() == null || !isFirstSave(encounter)) {
				return methodInvocation.proceed();
			}
			
			String labFormName = Context.getAdministrationService()
			        .getGlobalProperty(LabIntegrationConfig.GP_LABORATORY_FORM_NAME, LAB_FORM_NAME);
			if (!encounter.getForm().getName().equals(labFormName)) {
				return methodInvocation.proceed();
			}
			
			Optional<Obs> destinationObs = encounter.getObs().stream()
			        .filter(obs -> obs.getConcept().getConceptId().equals(DESTINATION_CONCEPT_ID)).findFirst();
			if (destinationObs.isPresent() && OPENELIS_DESTINATION.equals(destinationObs.get().getValueText())) {
				Optional<EncounterProvider> provider = encounter.getEncounterProviders().stream().findFirst();
				if (!provider.isPresent()) {
					log.warn("Lab encounter " + encounter.getUuid() + " has no providers, skipping order creation");
					return methodInvocation.proceed();
				}
				
				CareSetting careSetting = Context.getOrderService().getCareSetting(2);
				List<TestOrder> created = orderTickedTests(encounter, provider.get().getProvider(), careSetting);
				log.info("Lab encounter " + encounter.getUuid() + ": " + created.size() + " new test order(s)");
			}
			
			log.info("EncounterAdvice Completed Modifying the Form Encounter : " + labFormName);
			return methodInvocation.proceed();
		}
	}
	
	/**
	 * Lab orders are created when the Lab form is first saved, the save that labonfhir sends to the
	 * LIS. Saving the encounter again, as an edit does, creates no orders.
	 */
	static boolean isFirstSave(Encounter encounter) {
		return encounter.getEncounterId() == null;
	}
	
	/**
	 * Adds a test order for each test ticked in the encounter. Orders the encounter already holds are
	 * kept, and a test that already has one is not ordered again.
	 */
	static List<TestOrder> orderTickedTests(Encounter encounter, Provider orderer, CareSetting careSetting) {
		Set<Concept> alreadyOrdered = new HashSet<>();
		for (Order existing : encounter.getOrders()) {
			if (!Boolean.TRUE.equals(existing.getVoided()) && existing.getAction() != Order.Action.DISCONTINUE) {
				alreadyOrdered.add(existing.getConcept());
			}
		}
		
		Set<Concept> testsToOrder = new LinkedHashSet<>();
		for (Obs obs : encounter.getObs()) {
			Concept test = obs.getValueCoded();
			if (test != null && test.getConceptClass() != null && TEST_CLASS.equals(test.getConceptClass().getName())
			        && !alreadyOrdered.contains(test)) {
				testsToOrder.add(test);
			}
		}
		
		List<TestOrder> created = new ArrayList<>();
		for (Concept test : testsToOrder) {
			TestOrder order = new TestOrder();
			order.setConcept(test);
			order.setPatient(encounter.getPatient());
			order.setOrderer(orderer);
			order.setCareSetting(careSetting);
			encounter.addOrder(order);
			created.add(order);
		}
		return created;
	}
	
	@Override
	public boolean isPerInstance() {
		return false;
	}
	
	@Override
	public boolean matches(Method method, Class<?> targetClass) {
		if (method.getName().equals("saveEncounter")) {
			return true;
		}
		return false;
	}
	
}
