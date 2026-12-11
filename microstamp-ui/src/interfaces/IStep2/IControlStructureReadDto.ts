import type { IComponentBorder } from "./IComponent";
import type { IConnectionStyle } from "./IConnection";
import type { IInteractionType } from "./IInteraction/Enums";

interface IControlStructureComponentDto {
	id: string;
	name: string;
	code: string;
	isVisible: boolean;
	father: { id: string } | null;
	border: IComponentBorder;
	type: string;
}

interface IControlStructureInteractionDto {
	id: string;
	name: string;
	code: string;
	interactionType: IInteractionType;
}

interface IControlStructureConnectionDto {
	id: string;
	code: string;
	source: { id: string };
	target: { id: string };
	style: IConnectionStyle;
	interactions: IControlStructureInteractionDto[] | null;
}

interface IControlStructurePositionDto {
	x: number;
	y: number;
}

interface IControlStructureDimensionsDto {
	width: number;
	height: number;
}

interface IControlStructureAnchorDto {
	side: "top" | "bottom" | "left" | "right";
	ratio: number;
}

interface IControlStructureComponentLayoutDto {
	componentId: string;
	position: IControlStructurePositionDto;
	dimensions: IControlStructureDimensionsDto;
}

interface IControlStructureConnectionLayoutDto {
	connectionId: string;
	sourceAnchor: IControlStructureAnchorDto;
	targetAnchor: IControlStructureAnchorDto;
}

interface IControlStructureInteractionLayoutDto {
	interactionId: string;
	distance: number;
	layoutOffset: IControlStructurePositionDto;
}

interface IControlStructureLayoutDto {
	schemaVersion: number;
	componentLayouts: IControlStructureComponentLayoutDto[];
	connectionLayouts: IControlStructureConnectionLayoutDto[];
	interactionLayouts: IControlStructureInteractionLayoutDto[];
}

interface IControlStructureReadDto {
	analysisId: string;
	components: IControlStructureComponentDto[];
	connections: IControlStructureConnectionDto[];
	layout?: IControlStructureLayoutDto | null;
}

export type {
	IControlStructureAnchorDto,
	IControlStructureComponentDto,
	IControlStructureComponentLayoutDto,
	IControlStructureConnectionDto,
	IControlStructureConnectionLayoutDto,
	IControlStructureDimensionsDto,
	IControlStructureInteractionDto,
	IControlStructureInteractionLayoutDto,
	IControlStructureLayoutDto,
	IControlStructurePositionDto,
	IControlStructureReadDto
};
