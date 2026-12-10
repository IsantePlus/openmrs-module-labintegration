/**
 * This Source Code Form is subject to the terms of the Mozilla Public License,
 * v. 2.0. If a copy of the MPL was not distributed with this file, You can
 * obtain one at http://mozilla.org/MPL/2.0/. OpenMRS is also distributed under
 * the terms of the Healthcare Disclaimer located at http://openmrs.org/license.
 * <p>
 * Copyright (C) OpenMRS Inc. OpenMRS is a registered trademark and the OpenMRS
 * graphic logo is a trademark of OpenMRS Inc.
 */
package org.openmrs.module.labintegration.api;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.Mock;
import org.mockito.runners.MockitoJUnitRunner;
import org.openmrs.Concept;
import org.openmrs.Encounter;
import org.openmrs.Obs;
import org.openmrs.module.labintegration.api.exception.LabIntegrationException;
import org.openmrs.module.labintegration.api.hl7.OrderSenderManager;
import org.openmrs.module.labintegration.api.hl7.openelis.OpenElisHL7Config;
import org.openmrs.module.labintegration.api.impl.LabIntegrationServiceImpl;
import org.openmrs.module.labintegration.api.model.OrderDestination;

import static org.mockito.Matchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * This is a unit test, which verifies logic in LabIntegrationService. It doesn't extend
 * BaseModuleContextSensitiveTest, thus it is run without the in-memory DB and Spring context.
 */
@RunWith(MockitoJUnitRunner.class)
public class LabIntegrationServiceTest {
	
	@Mock
	private OpenElisHL7Config openElisHL7Config;
	
	@Mock
	private OrderSenderManager orderSenderManager;
	
	private LabIntegrationServiceImpl service;
	
	@Before
	public void setUp() {
		service = new LabIntegrationServiceImpl();
		service.setOpenElisHL7Config(openElisHL7Config);
		service.setOrderSenderManager(orderSenderManager);
	}
	
	@Test(expected = LabIntegrationException.class)
	public void doOrder_shouldRefuseOpenElisWhenItIsNotConfigured() throws Exception {
		when(openElisHL7Config.isOpenElisConfigured()).thenReturn(false);
		
		service.doOrder(encounterBoundFor("OpenELIS"));
	}
	
	@Test
	public void doOrder_shouldSendSccOrdersThroughTheOrderSenderManager() throws Exception {
		Encounter encounter = encounterBoundFor("SCC");
		
		service.doOrder(encounter);
		
		verify(orderSenderManager).sendOrders(encounter, OrderDestination.SCC);
	}
	
	@Test
	public void doOrder_shouldNotSendOpenElisOrdersThroughTheOrderSenderManager() throws Exception {
		when(openElisHL7Config.isOpenElisConfigured()).thenReturn(true);
		
		service.doOrder(encounterBoundFor("OpenELIS"));
		
		verify(orderSenderManager, never()).sendOrders(any(Encounter.class), any(OrderDestination.class));
	}
	
	private Encounter encounterBoundFor(String destination) {
		Concept destinationConcept = new Concept();
		destinationConcept.setUuid(OrderDestination.ORDER_DESTINATION_CONCEPT_UUID);
		Obs obs = new Obs();
		obs.setConcept(destinationConcept);
		obs.setValueText(destination);
		Encounter encounter = new Encounter();
		encounter.addObs(obs);
		return encounter;
	}
}
