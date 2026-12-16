import type { IComponentBorder, IComponentType } from "./IComponent";
import type { IConnectionStyle } from "./IConnection";
import type { IInteractionType } from "./IInteraction/Enums";
import type {
	IControlStructureAnchorDto,
	IControlStructureDimensionsDto,
	IControlStructurePositionDto
} from "./IControlStructureReadDto";

type ILayoutReference =
	| { componentId: string; canvasId?: never }
	| { componentId?: never; canvasId: string };

type IConnectionLayoutReference =
	| { connectionId: string; canvasId?: never }
	| { connectionId?: never; canvasId: string };

type IInteractionLayoutReference =
	| { interactionId: string; canvasId?: never }
	| { interactionId?: never; canvasId: string };

interface IControlStructureComponentInsertDto {
	id?: string;
	canvasId?: string;
	name: string;
	code: string;
	isVisible: boolean;
	fatherCode: string | null;
	border: IComponentBorder;
	type: IComponentType;
}

interface IControlStructureInteractionInsertDto {
	id?: string;
	canvasId?: string;
	name: string;
	code: string;
	interactionType: IInteractionType;
}

interface IControlStructureConnectionInsertDto {
	id?: string;
	canvasId?: string;
	code: string;
	sourceCode: string;
	targetCode: string;
	style: IConnectionStyle;
	interactions: IControlStructureInteractionInsertDto[];
}

type IControlStructureComponentLayoutInsertDto = ILayoutReference & {
	position: IControlStructurePositionDto;
	dimensions: IControlStructureDimensionsDto;
};

type IControlStructureConnectionLayoutInsertDto = IConnectionLayoutReference & {
	sourceAnchor: IControlStructureAnchorDto;
	targetAnchor: IControlStructureAnchorDto;
};

type IControlStructureInteractionLayoutInsertDto = IInteractionLayoutReference & {
	distance: number;
	layoutOffset: IControlStructurePositionDto;
};

interface IControlStructureLayoutInsertDto {
	schemaVersion: number;
	componentLayouts: IControlStructureComponentLayoutInsertDto[];
	connectionLayouts: IControlStructureConnectionLayoutInsertDto[];
	interactionLayouts: IControlStructureInteractionLayoutInsertDto[];
}

interface IControlStructureInsertDto {
	analysisId: string;
	environmentIncluded: boolean;
	components: IControlStructureComponentInsertDto[];
	connections: IControlStructureConnectionInsertDto[];
	environmentCanvasId?: string;
	layout?: IControlStructureLayoutInsertDto;
}

export type {
	IControlStructureComponentLayoutInsertDto,
	IControlStructureComponentInsertDto,
	IControlStructureConnectionLayoutInsertDto,
	IControlStructureConnectionInsertDto,
	IControlStructureInsertDto,
	IControlStructureInteractionInsertDto,
	IControlStructureInteractionLayoutInsertDto,
	IControlStructureLayoutInsertDto
};
