import type { IComponentBorder, IComponentType } from "./IComponent";
import type { IConnectionStyle } from "./IConnection";
import type { IInteractionType } from "./IInteraction/Enums";

interface IControlStructureComponentInsertDto {
	id?: string;
	name: string;
	code: string;
	isVisible: boolean;
	fatherCode: string | null;
	border: IComponentBorder;
	type: IComponentType;
}

interface IControlStructureInteractionInsertDto {
	id?: string;
	name: string;
	code: string;
	interactionType: IInteractionType;
}

interface IControlStructureConnectionInsertDto {
	id?: string;
	code: string;
	sourceCode: string;
	targetCode: string;
	style: IConnectionStyle;
	interactions: IControlStructureInteractionInsertDto[];
}

interface IControlStructureInsertDto {
	analysisId: string;
	environmentIncluded: boolean;
	components: IControlStructureComponentInsertDto[];
	connections: IControlStructureConnectionInsertDto[];
}

export type {
	IControlStructureComponentInsertDto,
	IControlStructureConnectionInsertDto,
	IControlStructureInsertDto,
	IControlStructureInteractionInsertDto
};
