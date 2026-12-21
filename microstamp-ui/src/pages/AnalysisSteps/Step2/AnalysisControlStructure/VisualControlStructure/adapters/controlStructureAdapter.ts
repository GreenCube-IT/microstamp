import { IComponentBorder, IComponentType } from "@interfaces/IStep2/IComponent";
import type {
	IControlStructureComponentLayoutInsertDto,
	IControlStructureComponentInsertDto,
	IControlStructureConnectionLayoutInsertDto,
	IControlStructureConnectionInsertDto,
	IControlStructureInsertDto,
	IControlStructureInteractionLayoutInsertDto,
	IControlStructureLayoutDto,
	IControlStructureLayoutInsertDto,
	IControlStructureReadDto
} from "@interfaces/IStep2";
import type { CanvasInitialData, ComponentData, ConnectionData } from "../domain/types";
import type { CanvasSnapshotItem } from "../canvas/JointCanvas";
import { DEFAULT_COMPONENT_SIZE } from "../canvas/visualConstants";
import { SUPPORTED_LAYOUT_SCHEMA_VERSION } from "../domain/constants";

function mapComponentType(type: string): IComponentType {
	switch (type) {
		case "Controller":
			return IComponentType.CONTROLLER;
		case "ControlledProcess":
			return IComponentType.CONTROLLED_PROCESS;
		case "Actuator":
			return IComponentType.ACTUATOR;
		case "Sensor":
			return IComponentType.SENSOR;
		case "Environment":
			return IComponentType.ENVIRONMENT;
		default:
			throw new Error(`Unsupported component type in control structure: ${type}`);
	}
}

function mapComponentBorder(border: string): IComponentBorder {
	switch (border) {
		case "SOLID":
			return IComponentBorder.SOLID;
		case "DASHED":
			return IComponentBorder.DASHED;
		case "ETCHED":
			return IComponentBorder.ETCHED;
		default:
			throw new Error(`Unsupported component border in control structure: ${border}`);
	}
}

function requireComponentId(componentId: string, componentIds: Set<string>, relationship: string) {
	if (!componentIds.has(componentId)) {
		throw new Error(`Control structure ${relationship} references unknown component ${componentId}.`);
	}
	return componentId;
}

function getSnapshotComponent(
	componentId: string | null | undefined,
	componentsByClientId: Map<string, ComponentData["component"]>,
	relationship: string
) {
	if (!componentId) {
		throw new Error(`Control structure connection is missing its ${relationship} component.`);
	}
	const component = componentsByClientId.get(componentId);
	if (!component) {
		throw new Error(`Control structure ${relationship} references unknown component ${componentId}.`);
	}
	return component;
}

function getComponentLayoutReference(
	component: ComponentData["component"]
) {
	return component.backendId
		? { componentId: component.backendId }
		: { canvasId: component.clientId };
}

function getConnectionLayoutReference(
	connection: ConnectionData["connection"]
) {
	return connection.backendId
		? { connectionId: connection.backendId }
		: { canvasId: connection.clientId };
}

function getInteractionLayoutReference(
	interaction: ConnectionData["connection"]["interactions"][number]
) {
	return interaction.backendId
		? { interactionId: interaction.backendId }
		: { canvasId: interaction.clientId };
}

export function mapControlStructureToCanvasData(
	snapshot: IControlStructureReadDto,
	preservedLayout?: IControlStructureLayoutDto
): CanvasInitialData {
	const layout = snapshot.layout ?? preservedLayout;
	if (layout && layout.schemaVersion !== SUPPORTED_LAYOUT_SCHEMA_VERSION) {
		throw new Error(
			`Unsupported control structure layout schema version: ${layout.schemaVersion}.`
		);
	}

	const componentIds = new Set(snapshot.components.map(component => component.id));
	const connectionIds = new Set(snapshot.connections.map(connection => connection.id));
	const interactionIds = new Set(
		snapshot.connections.flatMap(connection =>
			(connection.interactions ?? []).map(interaction => interaction.id)
		)
	);
	const projectedLayout = layout
		? {
				...layout,
				componentLayouts: layout.componentLayouts.filter(({ componentId }) =>
					componentIds.has(componentId)
				),
				connectionLayouts: layout.connectionLayouts.filter(({ connectionId }) =>
					connectionIds.has(connectionId)
				),
				interactionLayouts: layout.interactionLayouts.filter(({ interactionId }) =>
					interactionIds.has(interactionId)
				)
			}
		: undefined;
	const componentLayouts = new Map(
		(projectedLayout?.componentLayouts ?? []).map(componentLayout => [
			componentLayout.componentId,
			componentLayout
		])
	);
	const connectionLayouts = new Map(
		(projectedLayout?.connectionLayouts ?? []).map(connectionLayout => [
			connectionLayout.connectionId,
			connectionLayout
		])
	);
	const interactionLayouts = new Map(
		(projectedLayout?.interactionLayouts ?? []).map(interactionLayout => [
			interactionLayout.interactionId,
			interactionLayout
		])
	);
	const components = snapshot.components.map(component => {
		const componentLayout = componentLayouts.get(component.id);
		return {
			data: {
				kind: "component" as const,
				component: {
					backendId: component.id,
					clientId: component.id,
					name: component.name,
					code: component.code,
					type: mapComponentType(component.type),
					border: mapComponentBorder(component.border),
					fatherClientId: component.father
						? requireComponentId(component.father.id, componentIds, "parent")
						: null,
					isVisible: component.isVisible,
					width: componentLayout?.dimensions.width ?? DEFAULT_COMPONENT_SIZE.width,
					height: componentLayout?.dimensions.height ?? DEFAULT_COMPONENT_SIZE.height
				}
			},
			position: componentLayout?.position
		};
	});

	const connections = snapshot.connections.map(connection => {
		requireComponentId(connection.source.id, componentIds, "source");
		requireComponentId(connection.target.id, componentIds, "target");
		const connectionLayout = connectionLayouts.get(connection.id);

		const data: ConnectionData = {
			kind: "connection",
			connection: {
				backendId: connection.id,
				clientId: connection.id,
				code: connection.code,
				style: connection.style,
				interactions: (connection.interactions ?? []).map(interaction => {
					const interactionLayout = interactionLayouts.get(interaction.id);
					return {
						backendId: interaction.id,
						clientId: interaction.id,
						code: interaction.code,
						name: interaction.name,
						interactionType: interaction.interactionType,
						labelPosition: interactionLayout
							? {
									distance: interactionLayout.distance,
									offset: interactionLayout.layoutOffset
								}
							: undefined
					};
				})
			}
		};

		return {
			data,
			sourceClientId: connection.source.id,
			targetClientId: connection.target.id,
			sourceAnchor: connectionLayout?.sourceAnchor,
			targetAnchor: connectionLayout?.targetAnchor
		};
	});

	return {
		components,
		connections,
		...(projectedLayout ? { persistedLayout: projectedLayout } : {})
	};
}

export function mapCanvasSnapshotToControlStructureInsertDto(
	analysisId: string,
	snapshot: CanvasSnapshotItem[]
): IControlStructureInsertDto {
	const componentRecords = snapshot.flatMap(item =>
		item.data.kind === "component" ? [item.data] : []
	);
	const environmentRecords = componentRecords.filter(
		({ component }) => component.type === IComponentType.ENVIRONMENT
	);
	if (environmentRecords.length > 1) {
		throw new Error("A control structure can contain at most one Environment.");
	}

	const componentsByClientId = new Map(
		componentRecords.map(({ component }) => [component.clientId, component])
	);
	const componentSnapshotsByClientId = new Map(
		snapshot.flatMap(item =>
			item.data.kind === "component"
				? [[item.data.component.clientId, item] as const]
				: []
		)
	);
	const environmentIncluded = environmentRecords.length === 1;
	const components: IControlStructureComponentInsertDto[] = componentRecords
		.filter(({ component }) => component.type !== IComponentType.ENVIRONMENT)
		.map(({ component }) => {
			let fatherCode: string | null = null;
			if (component.fatherClientId) {
				const father = getSnapshotComponent(
					component.fatherClientId,
					componentsByClientId,
					"parent"
				);
				if (father.type === IComponentType.ENVIRONMENT) {
					throw new Error("Environment cannot be a component's parent.");
				}
				fatherCode = father.code;
			}

			return {
				...(component.backendId ? { id: component.backendId } : {}),
				...(component.backendId ? {} : { canvasId: component.clientId }),
				name: component.name,
				code: component.code,
				isVisible: component.isVisible,
				fatherCode,
				border: component.border,
				type: component.type
			};
		});

	const connections: IControlStructureConnectionInsertDto[] = snapshot.flatMap(item => {
		if (item.data.kind !== "connection") return [];
		const source = getSnapshotComponent(
			item.sourceClientId,
			componentsByClientId,
			"source"
		);
		const target = getSnapshotComponent(
			item.targetClientId,
			componentsByClientId,
			"target"
		);
		return [{
			...(item.data.connection.backendId ? { id: item.data.connection.backendId } : {}),
			...(item.data.connection.backendId
				? {}
				: { canvasId: item.data.connection.clientId }),
			code: item.data.connection.code,
			sourceCode: source.code,
			targetCode: target.code,
			style: item.data.connection.style,
			interactions: item.data.connection.interactions.map(interaction => ({
				...(interaction.backendId ? { id: interaction.backendId } : {}),
				...(interaction.backendId ? {} : { canvasId: interaction.clientId }),
				code: interaction.code,
				name: interaction.name,
				interactionType: interaction.interactionType
			}))
		}];
	});

	const componentLayouts: IControlStructureComponentLayoutInsertDto[] =
		componentRecords.map(({ component }) => {
			const item = componentSnapshotsByClientId.get(component.clientId);
			if (!item?.position) {
				throw new Error(`Component ${component.code} is missing its Canvas position.`);
			}
			return {
				...getComponentLayoutReference(component),
				position: { x: item.position.x, y: item.position.y },
				dimensions: {
					width: item.size?.width ?? component.width,
					height: item.size?.height ?? component.height
				}
			};
		});
	const connectionLayouts: IControlStructureConnectionLayoutInsertDto[] =
		snapshot.flatMap(item => {
			if (item.data.kind !== "connection") return [];
			return [{
				...getConnectionLayoutReference(item.data.connection),
				sourceAnchor: item.sourceAnchor ?? { side: "top", ratio: 0.5 },
				targetAnchor: item.targetAnchor ?? { side: "top", ratio: 0.5 }
			}];
		});
	const interactionLayouts: IControlStructureInteractionLayoutInsertDto[] =
		snapshot.flatMap(item => {
			if (item.data.kind !== "connection") return [];
			const connection = item.data.connection;
			return connection.interactions.map((interaction, index) => ({
				...getInteractionLayoutReference(interaction),
				distance: interaction.labelPosition?.distance ??
					(index + 1) / (connection.interactions.length + 1),
				layoutOffset: interaction.labelPosition?.offset ?? {
					x: 0,
					y: index % 2 === 0 ? -12 : 12
				}
			}));
		});
	const layout: IControlStructureLayoutInsertDto = {
		schemaVersion: SUPPORTED_LAYOUT_SCHEMA_VERSION,
		componentLayouts,
		connectionLayouts,
		interactionLayouts
	};

	return {
		analysisId,
		environmentIncluded,
		components,
		connections,
		...(environmentRecords[0] && !environmentRecords[0].component.backendId
			? { environmentCanvasId: environmentRecords[0].component.clientId }
			: {}),
		layout
	};
}
