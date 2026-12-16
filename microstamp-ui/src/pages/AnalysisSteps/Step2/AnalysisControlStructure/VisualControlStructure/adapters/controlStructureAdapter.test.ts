import { describe, expect, it } from "vitest";
import { IComponentBorder, IComponentType } from "@interfaces/IStep2/IComponent";
import { IConnectionStyle } from "@interfaces/IStep2/IConnection";
import { IInteractionType } from "@interfaces/IStep2/IInteraction/Enums";
import type { IControlStructureReadDto } from "@interfaces/IStep2";
import {
	DEFAULT_LINK_ANCHOR,
	getDefaultComponentPosition
} from "../canvas/layoutDefaults";
import { DEFAULT_COMPONENT_SIZE } from "../canvas/visualConstants";
import type { CanvasSnapshotItem } from "../canvas/JointCanvas";
import { getBorderDashArray } from "../canvas/shapes";
import {
	mapCanvasSnapshotToControlStructureInsertDto,
	mapControlStructureToCanvasData
} from "./controlStructureAdapter";

describe("mapControlStructureToCanvasData", () => {
	it("maps component hierarchy, environment, connections, and interactions", () => {
		const snapshot: IControlStructureReadDto = {
			analysisId: "analysis-1",
			components: [
				{
					id: "controller-1",
					name: "Controller",
					code: "C.01",
					isVisible: true,
					father: null,
					border: IComponentBorder.SOLID,
					type: "Controller"
				},
				{
					id: "process-1",
					name: "Process",
					code: "P.01",
					isVisible: false,
					father: { id: "controller-1" },
					border: IComponentBorder.DASHED,
					type: "ControlledProcess"
				},
				{
					id: "environment-1",
					name: "Environment",
					code: "Env",
					isVisible: true,
					father: null,
					border: IComponentBorder.SOLID,
					type: "Environment"
				}
			],
			connections: [
				{
					id: "connection-1",
					code: "Cn.01",
					source: { id: "environment-1" },
					target: { id: "process-1" },
					style: IConnectionStyle.ETCHED,
					interactions: [
						{
							id: "interaction-1",
							name: "Input",
							code: "In.01",
							interactionType: IInteractionType.PROCESS_INPUT
						}
					]
				}
			]
		};

		const result = mapControlStructureToCanvasData(snapshot);

		expect(result.components).toHaveLength(3);
		expect(result.components[0]).toMatchObject({
			data: {
				component: {
					width: DEFAULT_COMPONENT_SIZE.width,
					height: DEFAULT_COMPONENT_SIZE.height
				}
			}
		});
		expect(result.components[0].position).toBeUndefined();
		expect(result.components[0].data.component).toMatchObject({
			backendId: "controller-1",
			clientId: "controller-1",
			type: IComponentType.CONTROLLER,
			border: IComponentBorder.SOLID,
			fatherClientId: null
		});
		expect(result.components[1].data.component).toMatchObject({
			backendId: "process-1",
			clientId: "process-1",
			type: IComponentType.CONTROLLED_PROCESS,
			border: IComponentBorder.DASHED,
			fatherClientId: "controller-1",
			isVisible: false
		});
		expect(result.components[2].data.component.type).toBe(IComponentType.ENVIRONMENT);
		expect(result.components[2].data.component.fatherClientId).toBeNull();
		expect(result.connections[0]).toMatchObject({
			sourceClientId: "environment-1",
			targetClientId: "process-1",
			data: {
				kind: "connection",
				connection: {
					backendId: "connection-1",
					clientId: "connection-1",
					style: IConnectionStyle.ETCHED,
					interactions: [
						{
							backendId: "interaction-1",
							clientId: "interaction-1",
							interactionType: IInteractionType.PROCESS_INPUT
						}
					]
				}
			}
		});
	});

	it("hydrates saved layout by backend IDs and ignores stale layout references", () => {
		const snapshot: IControlStructureReadDto = {
			analysisId: "analysis-1",
			components: [
				{
					id: "component-1",
					name: "Controller",
					code: "C.01",
					isVisible: true,
					father: null,
					border: IComponentBorder.SOLID,
					type: "Controller"
				},
				{
					id: "component-2",
					name: "Process",
					code: "P.01",
					isVisible: true,
					father: null,
					border: IComponentBorder.SOLID,
					type: "ControlledProcess"
				}
			],
			connections: [
				{
					id: "connection-1",
					code: "Cn.01",
					source: { id: "component-1" },
					target: { id: "component-2" },
					style: IConnectionStyle.SOLID,
					interactions: [{
						id: "interaction-1",
						name: "Action",
						code: "A.01",
						interactionType: IInteractionType.CONTROL_ACTION
					}]
				}
			],
			layout: {
				schemaVersion: 1,
				componentLayouts: [
					{
						componentId: "component-1",
						position: { x: 120, y: 240 },
						dimensions: { width: 280, height: 140 }
					},
					{
						componentId: "removed-component",
						position: { x: 1, y: 2 },
						dimensions: { width: 30, height: 40 }
					}
				],
				connectionLayouts: [
					{
						connectionId: "connection-1",
						sourceAnchor: { side: "left", ratio: 0.25 },
						targetAnchor: { side: "bottom", ratio: 0.75 }
					},
					{
						connectionId: "removed-connection",
						sourceAnchor: { side: "top", ratio: 0.5 },
						targetAnchor: { side: "top", ratio: 0.5 }
					}
				],
				interactionLayouts: [
					{
						interactionId: "interaction-1",
						distance: 0.4,
						layoutOffset: { x: 8, y: -6 }
					},
					{
						interactionId: "removed-interaction",
						distance: 0.5,
						layoutOffset: { x: 0, y: 0 }
					}
				]
			}
		};
		const savedLayout = snapshot.layout;
		if (!savedLayout) throw new Error("Expected fixture layout.");

		const result = mapControlStructureToCanvasData(snapshot);

		expect(result.components[0]).toMatchObject({
			position: { x: 120, y: 240 },
			data: { component: { width: 280, height: 140 } }
		});
		expect(result.components[1]).toMatchObject({
			data: {
				component: {
					width: DEFAULT_COMPONENT_SIZE.width,
					height: DEFAULT_COMPONENT_SIZE.height
				}
			}
		});
		expect(result.connections[0]).toMatchObject({
			sourceAnchor: { side: "left", ratio: 0.25 },
			targetAnchor: { side: "bottom", ratio: 0.75 },
			data: {
				connection: {
					interactions: [{
						labelPosition: {
							distance: 0.4,
							offset: { x: 8, y: -6 }
						}
					}]
				}
			}
		});
		expect(result.persistedLayout).toEqual({
			...savedLayout,
			componentLayouts: [savedLayout.componentLayouts[0]],
			connectionLayouts: [savedLayout.connectionLayouts[0]],
			interactionLayouts: [savedLayout.interactionLayouts[0]]
		});

		const canonicalResult = mapControlStructureToCanvasData(
			{ ...snapshot, layout: null },
			result.persistedLayout
		);
		expect(canonicalResult.components[0].position).toEqual({ x: 120, y: 240 });
	});

	it("rejects layout versions the editor does not support", () => {
		expect(() => mapControlStructureToCanvasData({
			analysisId: "analysis-1",
			components: [],
			connections: [],
			layout: {
				schemaVersion: 2,
				componentLayouts: [],
				connectionLayouts: [],
				interactionLayouts: []
			}
		})).toThrow("Unsupported control structure layout schema version: 2");
	});

	it("maps a valid empty structure to an empty editor snapshot", () => {
		expect(mapControlStructureToCanvasData({
			analysisId: "analysis-1",
			components: [],
			connections: []
		})).toEqual({ components: [], connections: [] });
	});

	it("rejects relationships that reference components outside the snapshot", () => {
		expect(() => mapControlStructureToCanvasData({
			analysisId: "analysis-1",
			components: [],
			connections: [{
				id: "connection-1",
				code: "Cn.01",
				source: { id: "missing-source" },
				target: { id: "missing-target" },
				style: IConnectionStyle.SOLID,
				interactions: []
			}]
		})).toThrow("references unknown component");
	});
});

describe("mapCanvasSnapshotToControlStructureInsertDto", () => {
	it("maps a complete domain and layout snapshot using backend IDs or canvas IDs", () => {
		const snapshot: CanvasSnapshotItem[] = [
			{
				data: {
					kind: "component",
					component: {
						backendId: "controller-1",
						clientId: "controller-client",
						name: "Controller",
						code: "C.01",
						type: IComponentType.CONTROLLER,
						border: IComponentBorder.SOLID,
						fatherClientId: null,
						isVisible: true,
						width: 180,
						height: 72
					}
				},
				position: { x: 100, y: 200 },
				size: { width: 180, height: 72 }
			},
			{
				data: {
					kind: "component",
					component: {
						clientId: "process-client",
						name: "Process",
						code: "P.01",
						type: IComponentType.CONTROLLED_PROCESS,
						border: IComponentBorder.DASHED,
						fatherClientId: "controller-client",
						isVisible: false,
						width: 180,
						height: 72
					}
				},
				position: { x: 300, y: 400 }
			},
			{
				data: {
					kind: "component",
					component: {
						backendId: "environment-1",
						clientId: "environment-client",
						name: "Environment",
						code: "Env",
						type: IComponentType.ENVIRONMENT,
						border: IComponentBorder.SOLID,
						fatherClientId: null,
						isVisible: true,
						width: 180,
						height: 72
					}
				},
				position: { x: 500, y: 600 },
				size: { width: 180, height: 72 }
			},
		{
				data: {
					kind: "connection",
					connection: {
						backendId: "connection-1",
						clientId: "connection-client",
						code: "Cn.01",
						style: IConnectionStyle.ETCHED,
						interactions: [
							{
								backendId: "interaction-1",
								clientId: "interaction-client",
								code: "In.01",
								name: "Input",
								interactionType: IInteractionType.PROCESS_INPUT
							},
							{
								clientId: "new-interaction-client",
								code: "In.02",
								name: "New input",
								interactionType: IInteractionType.DISTURBANCE
							}
						]
					}
				},
				sourceClientId: "environment-client",
				targetClientId: "process-client",
				sourceAnchor: { side: "left", ratio: 0.25 },
				targetAnchor: { side: "bottom", ratio: 0.75 }
			},
			{
				data: {
					kind: "connection",
					connection: {
						clientId: "new-connection-client",
						code: "Cn.02",
						style: IConnectionStyle.SOLID,
						interactions: []
					}
				},
				sourceClientId: "controller-client",
				targetClientId: "process-client"
			}
		];

		expect(mapCanvasSnapshotToControlStructureInsertDto("analysis-1", snapshot)).toEqual({
			analysisId: "analysis-1",
			environmentIncluded: true,
			components: [
				{
					id: "controller-1",
					name: "Controller",
					code: "C.01",
					isVisible: true,
					fatherCode: null,
					border: IComponentBorder.SOLID,
					type: IComponentType.CONTROLLER
				},
				{
					canvasId: "process-client",
					name: "Process",
					code: "P.01",
					isVisible: false,
					fatherCode: "C.01",
					border: IComponentBorder.DASHED,
					type: IComponentType.CONTROLLED_PROCESS
				}
			],
			connections: [
				{
					id: "connection-1",
					code: "Cn.01",
					sourceCode: "Env",
					targetCode: "P.01",
					style: IConnectionStyle.ETCHED,
					interactions: [
						{
							id: "interaction-1",
							code: "In.01",
							name: "Input",
							interactionType: IInteractionType.PROCESS_INPUT
						},
						{
							canvasId: "new-interaction-client",
							code: "In.02",
							name: "New input",
							interactionType: IInteractionType.DISTURBANCE
						}
					]
				},
				{
					canvasId: "new-connection-client",
					code: "Cn.02",
					sourceCode: "C.01",
					targetCode: "P.01",
					style: IConnectionStyle.SOLID,
					interactions: []
				}
			],
			layout: {
				schemaVersion: 1,
				componentLayouts: [
					{
						componentId: "controller-1",
						position: { x: 100, y: 200 },
						dimensions: { width: 180, height: 72 }
					},
					{
						canvasId: "process-client",
						position: { x: 300, y: 400 },
						dimensions: { width: 180, height: 72 }
					},
					{
						componentId: "environment-1",
						position: { x: 500, y: 600 },
						dimensions: { width: 180, height: 72 }
					}
				],
				connectionLayouts: [
					{
						connectionId: "connection-1",
						sourceAnchor: { side: "left", ratio: 0.25 },
						targetAnchor: { side: "bottom", ratio: 0.75 }
					},
					{
						canvasId: "new-connection-client",
						sourceAnchor: { side: "top", ratio: 0.5 },
						targetAnchor: { side: "top", ratio: 0.5 }
					}
				],
				interactionLayouts: [
					{
						interactionId: "interaction-1",
						distance: 1 / 3,
						layoutOffset: { x: 0, y: -12 }
					},
					{
						canvasId: "new-interaction-client",
						distance: 2 / 3,
						layoutOffset: { x: 0, y: 12 }
					}
				]
			}
		});
	});

	it("rejects unresolved parent and connection references", () => {
		const component: CanvasSnapshotItem = {
			data: {
				kind: "component",
				component: {
					clientId: "component-1",
					name: "Component",
					code: "C.01",
					type: IComponentType.CONTROLLER,
					border: IComponentBorder.SOLID,
					fatherClientId: "missing-parent",
					isVisible: true,
					width: 180,
					height: 72
				}
			}
		};

		expect(() =>
			mapCanvasSnapshotToControlStructureInsertDto("analysis-1", [component])
		).toThrow("parent references unknown component");
		expect(() =>
			mapCanvasSnapshotToControlStructureInsertDto("analysis-1", [
				{
					data: {
						kind: "connection",
						connection: {
							clientId: "connection-1",
							code: "Cn.01",
							style: IConnectionStyle.SOLID,
							interactions: []
						}
					},
					sourceClientId: "missing-source",
					targetClientId: "missing-target"
				}
			])
		).toThrow("source references unknown component");
	});

	it("sends an empty complete structure when the canvas is empty", () => {
		expect(mapCanvasSnapshotToControlStructureInsertDto("analysis-1", [])).toEqual({
			analysisId: "analysis-1",
			environmentIncluded: false,
			components: [],
			connections: [],
			layout: {
				schemaVersion: 1,
				componentLayouts: [],
				connectionLayouts: [],
				interactionLayouts: []
			}
		});
	});

	it("sends the existing client ID for a newly added Environment", () => {
		const environment: CanvasSnapshotItem = {
			data: {
				kind: "component",
				component: {
					clientId: "new-environment",
					name: "Environment",
					code: "Env",
					type: IComponentType.ENVIRONMENT,
					border: IComponentBorder.SOLID,
					fatherClientId: null,
					isVisible: true,
					width: 180,
					height: 72
				}
			},
			position: { x: 10, y: 20 },
			size: { width: 180, height: 72 }
		};

		expect(mapCanvasSnapshotToControlStructureInsertDto("analysis-1", [environment]))
			.toMatchObject({
				environmentIncluded: true,
				environmentCanvasId: "new-environment",
				layout: {
					componentLayouts: [{
						canvasId: "new-environment",
						position: { x: 10, y: 20 }
					}]
				}
			});
	});

	it("rejects a component snapshot without a position rather than inventing saved layout", () => {
		const component: CanvasSnapshotItem = {
			data: {
				kind: "component",
				component: {
					clientId: "component-1",
					name: "Controller",
					code: "C.01",
					type: IComponentType.CONTROLLER,
					border: IComponentBorder.SOLID,
					fatherClientId: null,
					isVisible: true,
					width: 180,
					height: 72
				}
			}
		};
		expect(() => mapCanvasSnapshotToControlStructureInsertDto("analysis-1", [component]))
			.toThrow("Component C.01 is missing its Canvas position.");
	});
});

describe("default canvas layout", () => {
	it("uses the current sequential offset and top-centered link anchor", () => {
		expect(getDefaultComponentPosition(0, { x: 500, y: 300 })).toEqual({
			x: 405,
			y: 262
		});
		expect(getDefaultComponentPosition(1, { x: 500, y: 300 })).toEqual({
			x: 427,
			y: 284
		});
		expect(DEFAULT_LINK_ANCHOR).toEqual({
			name: "sideRatio",
			args: { side: "top", ratio: 0.5 }
		});
	});

	it("renders component border styles from their domain values", () => {
		expect(getBorderDashArray(IComponentBorder.SOLID)).toBe("none");
		expect(getBorderDashArray(IComponentBorder.DASHED)).toBe("8 4");
		expect(getBorderDashArray(IComponentBorder.ETCHED)).toBe("2 2");
	});
});
