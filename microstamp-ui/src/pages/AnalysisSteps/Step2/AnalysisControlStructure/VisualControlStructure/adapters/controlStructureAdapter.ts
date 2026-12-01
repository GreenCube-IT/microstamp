import { IComponentBorder, IComponentType } from "@interfaces/IStep2/IComponent";
import type {
	IControlStructureComponentInsertDto,
	IControlStructureConnectionInsertDto,
	IControlStructureInsertDto,
	IControlStructureReadDto
} from "@interfaces/IStep2";
import type { CanvasInitialData, ComponentData, ConnectionData } from "../domain/types";
import type { CanvasSnapshotItem } from "../canvas/JointCanvas";
import { DEFAULT_COMPONENT_SIZE } from "../canvas/visualConstants";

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

export function mapControlStructureToCanvasData(
	snapshot: IControlStructureReadDto
): CanvasInitialData {
	const componentIds = new Set(snapshot.components.map(component => component.id));
	const components: ComponentData[] = snapshot.components.map(component => ({
		kind: "component",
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
			width: DEFAULT_COMPONENT_SIZE.width,
			height: DEFAULT_COMPONENT_SIZE.height
		}
	}));

	const connections = snapshot.connections.map(connection => {
		requireComponentId(connection.source.id, componentIds, "source");
		requireComponentId(connection.target.id, componentIds, "target");

		const data: ConnectionData = {
			kind: "connection",
			connection: {
				backendId: connection.id,
				clientId: connection.id,
				code: connection.code,
				style: connection.style,
				interactions: (connection.interactions ?? []).map(interaction => ({
					backendId: interaction.id,
					clientId: interaction.id,
					code: interaction.code,
					name: interaction.name,
					interactionType: interaction.interactionType
				}))
			}
		};

		return {
			data,
			sourceClientId: connection.source.id,
			targetClientId: connection.target.id
		};
	});

	return { components, connections };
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
			code: item.data.connection.code,
			sourceCode: source.code,
			targetCode: target.code,
			style: item.data.connection.style,
			interactions: item.data.connection.interactions.map(interaction => ({
				...(interaction.backendId ? { id: interaction.backendId } : {}),
				code: interaction.code,
				name: interaction.name,
				interactionType: interaction.interactionType
			}))
		}];
	});

	return {
		analysisId,
		environmentIncluded,
		components,
		connections
	};
}
